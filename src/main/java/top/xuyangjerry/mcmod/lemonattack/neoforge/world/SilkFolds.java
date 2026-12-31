package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class SilkFolds {
    private SilkFolds() {}

    // Only the two independent through roads of a planned crossing may
    // exchange players. Project onto the opposite lane in its own chart.
    public static List<Vec3> branches(Vec3 source, double t) {
        var p=SilkSurface.layout().at(source.x,source.z);
        if (p.junction().kind()!=SilkJunction.Kind.PINCH) return List.of();
        double v=p.along(source.x,source.z);
        double u=p.across(source.x,source.z);
        if (Math.abs(v)>24 || Math.abs(Math.abs(u)-SilkLayout.LANE)>12
                || Math.abs(source.y-64)>6) return List.of();
        Vec3 target=SilkSurface.world(source,t);
        Vec3 seed=p.point(-Math.copySign(SilkLayout.LANE,u),v);
        Vec3 other=SilkSurface.inverse(target,seed,t);
        double opposite=p.across(other.x,other.z);
        if (u*opposite>=0 || Math.abs(Math.abs(opposite)-SilkLayout.LANE)>12
                || Math.abs(p.along(other.x,other.z))>24 || Math.abs(other.y-64)>15
                || SilkSurface.world(other,t).distanceToSqr(target)>1e-6) return List.of();
        return List.of(other);
    }

    public static HitResult pick(Entity viewer,Vec3 eye,Vec3 direction,double blocks,
                                 double entities,double t,float partial) {
        var frame=viewer instanceof Player player ? SilkFlight.view(player,eye,t,partial)
                : SilkSurface.frame(eye,t);
        Vec3 start=viewer instanceof Player ? frame.center() : SilkSurface.world(eye,t);
        return new SilkRay(viewer,start,frame.global(direction),blocks,entities,t).trace(eye,direction);
    }

    private record Track(Vec3 feet, long tick, long cooldown) {}
    private static final ThreadLocal<Map<Player,Track>> TRACKS = ThreadLocal.withInitial(WeakHashMap::new);

    public static void tick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.isLocalPlayer()) update(player);
    }

    // The connection restores the last accepted packet position AFTER doTick.
    // Rebase only after that restore, never inside ServerPlayer's travel tick.
    public static void serverTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            update(player);
            if (SilkPose.rebase(player)) TRACKS.get().remove(player);
        }
    }

    static boolean supportedUnderneath(Player player) {
        AABB box=player.getBoundingBox();
        double bottom=Math.ceil(box.maxY);
        int layer=SilkTerrain.index(bottom);
        if (bottom<SilkTerrain.bottom(layer) || bottom>SilkTerrain.upper(layer)-SilkTerrain.THICKNESS
                || bottom-box.maxY>0.01) return false;
        AABB contact=new AABB(box.minX,bottom,box.minZ,box.maxX,bottom+0.01,box.maxZ);
        return player.level().getBlockCollisions(player,contact).iterator().hasNext();
    }

    private static void update(Player player) {
        var tracks = TRACKS.get();
        if (!SilkSurface.active(player.level()) || player.isPassenger() || player.isSpectator()
                || player.getAbilities().flying || !player.isAlive() || player.isFallFlying()) {
            tracks.remove(player);
            SilkTransit.clear(player);
            return;
        }
        long now = player.level().getGameTime();
        Track old = tracks.get(player);
        Vec3 feet = player.position();
        // Vanilla tests the floor below the upright proxy on idle ticks.
        // On the underside its head touches the road instead. Only restore
        // contact at constant height, with an actual solid directly overhead.
        // The final few millimeters of horizontal glide may not generate
        // another movement packet before vanilla clears the ground flag.
        if (player instanceof ServerPlayer && !player.onGround() && old!=null && now==old.tick+1
                && Math.abs(feet.y-old.feet.y)<1e-6 && feet.distanceToSqr(old.feet)<0.0001
                && supportedUnderneath(player)) {
            player.setOnGround(true);
            player.resetFallDistance();
        }
        tracks.put(player,new Track(feet,now,old == null ? 0 : old.cooldown));
        double t = SilkSurface.phase(player.level(),0);
        SilkTransit route = SilkTransit.get(player);
        if (route != null && (!route.valid(player) || !SilkTransit.supported(player,route.end))) {
            SilkTransit.clear(player);
            tracks.put(player,new Track(feet,now,now+6));
            return;
        }
        if (old == null || now < old.cooldown) return;
        if (route == null && now == old.tick+1 && feet.distanceToSqr(old.feet)<4) {
            route = SilkTransit.begin(player,old.feet,feet.subtract(old.feet),t);
        }
        if (route == null || !(player instanceof ServerPlayer server)) return;
        if (feet.y-route.start.y < route.span-0.08 || now-old.tick>2) return;
        Vec3 landing = route.end;
        var dest = SilkSurface.frame(landing.x,landing.z,t);
        Vec3 velocity = dest.local(route.momentum);
        // Only rebase the storage coordinates once both eye poses agree.
        server.connection.teleport(landing.x,landing.y,landing.z,server.getYRot(),server.getXRot());
        server.setDeltaMovement(velocity.x,0,velocity.z);
        server.hurtMarked = true;
        server.setOnGround(true);
        server.resetFallDistance();
        SilkTransit.clear(player);
        tracks.put(player,new Track(landing,now,now+6));
    }
}
