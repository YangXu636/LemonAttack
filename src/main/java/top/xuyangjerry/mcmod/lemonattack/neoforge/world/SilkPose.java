package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import java.util.EnumSet;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.joml.Quaternionf;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface.Frame;

/** Synchronize the transported camera basis separately from vanilla yaw/pitch.
 * Only the server chooses storage coordinates for a chart change. */
public final class SilkPose {
    private SilkPose() {}

    private record View(Vec3 eye,Quaternionf rotation,boolean ready) implements CustomPacketPayload {
        static final Type<View> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("lemonattack","silk_view"));
        static final StreamCodec<FriendlyByteBuf,View> CODEC=StreamCodec.of((buf,v)->{
            buf.writeVec3(v.eye);
            buf.writeQuaternion(v.rotation);
            buf.writeBoolean(v.ready);
        },buf->new View(buf.readVec3(),buf.readQuaternion(),buf.readBoolean()));
        public Type<View> type() { return TYPE; }
    }

    private record Rebase(Vec3 feet) implements CustomPacketPayload {
        static final Type<Rebase> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("lemonattack","silk_rebase"));
        static final StreamCodec<FriendlyByteBuf,Rebase> CODEC=StreamCodec.of(
                (buf,v)->buf.writeVec3(v.feet),buf->new Rebase(buf.readVec3()));
        public Type<Rebase> type() { return TYPE; }
    }

    private record Layout(long salt) implements CustomPacketPayload {
        static final Type<Layout> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("lemonattack","silk_layout"));
        static final StreamCodec<FriendlyByteBuf,Layout> CODEC=StreamCodec.of(
                (buf,v)->buf.writeLong(v.salt),buf->new Layout(buf.readLong()));
        public Type<Layout> type() { return TYPE; }
    }

    public static void login(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p)
            PacketDistributor.sendToPlayer(p,new Layout(SilkSurface.layout().salt));
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar=event.registrar("2");
        registrar.playToClient(Layout.TYPE,Layout.CODEC,(v,context)->SilkSurface.bind(v.salt));
        registrar.playToServer(View.TYPE,View.CODEC,(v,context)->accept((ServerPlayer)context.player(),v));
        registrar.playToClient(Rebase.TYPE,Rebase.CODEC,(v,context)->SilkFlight.expectRebase(context.player(),v.feet));
    }

    public static void send(Player player) {
        if (!SilkSurface.active(player.level()) || !player.isAlive() || player.isPassenger() || player.isSpectator()) return;
        Frame f=SilkFlight.view(player,player.getEyePosition(),0,1);
        PacketDistributor.sendToServer(new View(f.center(),SilkTransit.orientation(f),SilkFlight.ready(player)));
    }

    // The map is accessed only on the logical server's main thread.
    private record Sample(Frame frame,Vec3 proxy,long tick,long cooldown,boolean ready,Vec3 tickStart) {}
    private static final Map<ServerPlayer,Sample> SAMPLES=new WeakHashMap<>();

    public static Frame get(ServerPlayer p) {
        Sample s=SAMPLES.get(p);
        if (s==null) return null;
        long elapsed=p.level().getGameTime()-s.tick;
        if (elapsed<0 || elapsed>10 || !SilkSurface.active(p.level()) || p.isPassenger()
                || p.isSpectator() || !p.isAlive() || p.position().distanceToSqr(s.proxy)>100) {
            SAMPLES.remove(p);
            return null;
        }
        return s.frame;
    }

    private static void accept(ServerPlayer p,View v) {
        if (!SilkSurface.active(p.level()) || p.isPassenger() || p.isSpectator() || !p.isAlive()
                || !Double.isFinite(v.eye.lengthSqr()) || !v.rotation.isFinite()
                || Math.abs(v.rotation.lengthSquared()-1)>0.002) return;
        Frame last=get(p);
        Sample old=SAMPLES.get(p);
        long now=p.level().getGameTime();
        Vec3 proxy=p.getEyePosition();
        Vec3 mapped=SilkSurface.world(proxy,0);
        // Initial samples and discontinuities must agree with the server.
        // The client may subsequently lead a clamped/lagging storage proxy,
        // but only along a continuous trajectory tied to accepted movement.
        Vec3 tickStart=last==null ? mapped : now==old.tick ? old.tickStart : last.center();
        if (mapped.distanceToSqr(v.eye)>4*4) {
            if (last==null) return;
            // Multiple packets in a single server tick share a movement budget.
            long dt=Math.clamp(now-old.tick,1,5);
            double speed=p.isFallFlying() ? 32 : p.getAbilities().flying ? 5 : 6;
            if (v.eye.distanceTo(tickStart)>speed*dt+1) return;
            Vec3 axis=SilkSurface.world(proxy.add(0,1,0),0).subtract(mapped);
            Vec3 offset=v.eye.subtract(mapped);
            double depth=offset.dot(axis);
            int layer=SilkTerrain.index(proxy.y);
            double low=Math.max(p.level().getMinBuildHeight()+8,SilkTerrain.minY(layer,p.level().getMinBuildHeight())+3);
            double high=SilkTerrain.maxY(layer,p.level().getMaxBuildHeight())-3;
            boolean atLimit=(p.getY()<=low+0.1 && depth<0) || (p.getY()>=high-0.1 && depth>0);
            boolean clamped=atLimit && Math.abs(depth)<=1024 && offset.subtract(axis.scale(depth)).lengthSqr()<16
                    && offset.horizontalDistanceSqr()<=192*192;
            if (!clamped) {
                // Off the floor the inverse may lag during rapid motion or a
                // singularity, but cannot walk away from a stationary proxy.
                Vec3 movement=p.position().subtract(old.proxy);
                if (movement.lengthSqr()<1e-6 && offset.lengthSqr()>mapped.distanceToSqr(last.center())+1e-5)
                    return;
                Vec3 chart=SilkSurface.chart(v.eye,0);
                if (offset.lengthSqr()>32*32 && (chart.subtract(p.position()).horizontalDistanceSqr()>192*192
                        || movement.multiply(1,0,1).dot(chart.subtract(p.position()))< -8)) return;
            }
        }
        Frame frame=SilkTransit.basis(v.eye,new Quaternionf(v.rotation).normalize());
        SAMPLES.put(p,new Sample(frame,p.position(),now,old==null ? 0 : old.cooldown,v.ready,tickStart));
    }

    // Find a well-conditioned representation near the road instead of
    // continuing to extrapolate the old normal hundreds of blocks.
    static Vec3 nearbyCenter(Vec3 center) {
        Vec3[] best={null};
        double[] distance={28};
        SilkSpatial.layers(center,Vec3.ZERO,28,(x,z,layer)->{
            int datum=SilkTerrain.datum(layer);
            Vec3 seed=new Vec3(x*16+8,datum,z*16+8);
            if (SilkSurface.world(seed,0).distanceToSqr(center)>48*48) return;
            Vec3 candidate=SilkSurface.inverse(center,seed,0);
            // Empty buffer between the lanes also has a mathematical inverse.
            // It must not win over a real road when choosing a new proxy.
            var map=SilkSurface.layout();
            if (layer==0 ? map.buffer(candidate.x,candidate.z)
                    : map.strand(layer).distance(candidate.x,candidate.z)>14) return;
            if (Math.abs(candidate.y-datum)>=distance[0] || SilkSurface.world(candidate,0).distanceToSqr(center)>1e-6) return;
            best[0]=candidate;
            distance[0]=Math.abs(candidate.y-datum);
        });
        return best[0];
    }

    static boolean rebase(ServerPlayer p) {
        Frame frame=get(p);
        if (frame==null || SilkTransit.get(p)!=null || p.getCamera()!=p) return false;
        long now=p.level().getGameTime();
        Sample sample=SAMPLES.get(p);
        if (!sample.ready || now-sample.tick>2 || now<sample.cooldown) return false;
        double half=p.getBbHeight()/2;
        Vec3 center=frame.center().add(frame.up().scale(half-p.getEyeHeight()));
        Vec3 proxy=p.position().add(0,half,0);
        if (Math.abs(proxy.y-SilkTerrain.reference(proxy.y))<31 && SilkSurface.world(proxy,0).distanceToSqr(center)<12*12) return false;
        Vec3 candidate=nearbyCenter(center);
        if (candidate==null || candidate.distanceToSqr(proxy)<16*16) return false;
        Vec3 feet=candidate.add(0,-half,0);
        var level=p.serverLevel();
        var cp=new ChunkPos(BlockPos.containing(feet));
        if (!p.getChunkTrackingView().contains(cp) || p.connection.chunkSender.isPending(cp.toLong())
                || level.getChunkSource().getChunkNow(cp.x,cp.z)==null) return false;
        // An upright vanilla box can clip a slope while the rotated body is
        // clear. Try small vertical offsets, never move through a full layer.
        for (double lift:new double[]{0,0.125,-0.125,0.5,-0.5,1,-1}) {
            Vec3 dest=feet.add(0,lift,0);
            var box=p.getBoundingBox().move(dest.subtract(p.position())).deflate(1e-5);
            if (!level.getWorldBorder().isWithinBounds(box) || !level.hasChunksAt(
                    BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ))
                    || !level.noCollision(p,box)) continue;
            PacketDistributor.sendToPlayer(p,new Rebase(dest));
            p.connection.teleport(dest.x,dest.y,dest.z,p.getYRot(),p.getXRot(),
                    EnumSet.of(RelativeMovement.X_ROT,RelativeMovement.Y_ROT));
            SAMPLES.put(p,new Sample(frame,dest,now,now+40,false,frame.center()));
            return true;
        }
        return false;
    }
}
