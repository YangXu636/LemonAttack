package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

import static top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface.Frame;

/** A crossing is integrated in the gap, with feet in the old chart until touchdown.
 * The vanilla Y displacement encodes distance travelled, not the new chart's height. */
public final class SilkTransit {
    private static final ThreadLocal<Map<Player,SilkTransit>> ACTIVE =
            ThreadLocal.withInitial(WeakHashMap::new);
    public final Vec3 start;
    public final Vec3 end;
    public final double span;
    public final Vec3 momentum;
    private final double height;
    private final long began;
    private Vec3 bend = Vec3.ZERO;
    private Vec3 carry = Vec3.ZERO;
    private double rollBias;

    SilkTransit(Vec3 start, Vec3 end, double height, Vec3 momentum, long tick, double time) {
        this.start = start;
        this.end = end;
        this.height = height;
        this.momentum = momentum;
        this.began = tick;
        span = center(start,time).distanceTo(center(end,time));
    }

    public static SilkTransit get(Player player) {
        return ACTIVE.get().get(player);
    }

    public static void clear(Player player) {
        ACTIVE.get().remove(player);
    }

    static boolean supported(Player p, Vec3 point) {
        var level = p.level();
        if (!level.hasChunkAt(BlockPos.containing(point))) return false;
        AABB box = p.getBoundingBox().move(point.subtract(p.position())).deflate(1e-5);
        return level.getWorldBorder().isWithinBounds(box) && level.noCollision(p,box)
                && level.getBlockCollisions(p,box.move(0,-0.05,0)).iterator().hasNext();
    }

    static SilkTransit begin(Player p, Vec3 feet, Vec3 motion, double time) {
        if (feet.y < SilkTerrain.MIN_TOP || feet.y > SilkTerrain.MAX_TOP
                || Math.abs(feet.y-Math.rint(feet.y))>0.08 || motion.y < 0.12 || motion.y > 1.1
                || Math.abs(motion.y-1)<1e-4
                || !supported(p,feet) || p.isFallFlying() || p.isInWater() || p.isShiftKeyDown()) return null;
        Heights heights=(x,z) -> {
            var chunk = p.level().getChunkSource().getChunkNow(x>>4,z>>4);
            return chunk == null ? SilkTerrain.EMPTY : SilkTerrain.top(chunk,new BlockPos.MutableBlockPos(),x,z);
        };
        Vec3 other=destination(feet,time,heights);
        if (other == null || !supported(p,other)) return null;
        Vec3 momentum = SilkSurface.world(feet.add(motion.x,0,motion.z),time)
                .subtract(SilkSurface.world(feet,time));
        // Lead a running jump along the destination, retaining its tangent
        // velocity rather than bringing the player back to the launch axis.
        Vec3 landing=other;
        Vec3 target=SilkSurface.world(other,time);
        Vec3 projected=SilkSurface.inverse(target.add(momentum.scale(15)),other,time);
        int top=heights.top((int)Math.floor(projected.x),(int)Math.floor(projected.z));
        if (top==other.y && projected.subtract(other).horizontalDistanceSqr()<36) {
            Vec3 ahead=new Vec3(projected.x,top,projected.z);
            if (supported(p,ahead) && SilkSurface.world(ahead,time).distanceTo(target)<6) landing=ahead;
        }
        SilkTransit crossing = new SilkTransit(feet,landing,p.getBbHeight(),momentum,p.level().getGameTime(),time);
        crossing.carry=crossing.center(landing,time).subtract(crossing.center(other,time));
        if (crossing.span < 3 || crossing.span > 12) return null;
        crossing.shape(p,time);
        ACTIVE.get().put(p,crossing);
        return crossing;
    }

    @FunctionalInterface
    interface Heights { int top(int x, int z); }

    static Vec3 destination(Vec3 feet, double time, Heights heights) {
        var branches=SilkFolds.branches(feet,time);
        if (branches.isEmpty()) return null;
        Vec3 guess=branches.getFirst();
        int top=heights.top((int)Math.floor(guess.x),(int)Math.floor(guess.z));
        if (top<SilkTerrain.MIN_TOP || top>SilkTerrain.MAX_TOP) return null;
        Vec3 other=new Vec3(guess.x,top,guess.z);
        var source = SilkSurface.frame(feet.x,feet.z,time);
        var dest = SilkSurface.frame(other.x,other.z,time);
        if (source.up().dot(dest.up()) > -0.86) return null;
        Vec3 direction=SilkSurface.world(other,time).subtract(SilkSurface.world(feet,time)).normalize();
        if (direction.dot(source.up())<0.90 || direction.dot(dest.up())> -0.90) return null;
        double distance = SilkSurface.world(feet,time).distanceTo(SilkSurface.world(other,time));
        return distance >= 5.5 && distance <= 13 ? other : null;
    }

    public boolean valid(Player player) {
        Vec3 feet = player.position();
        return player.level().getGameTime()-began < 70 && feet.subtract(start).horizontalDistanceSqr()<9
                && feet.y >= start.y-0.1 && feet.y <= start.y+span+1
                && !player.isFallFlying() && !player.getAbilities().flying && !player.isPassenger()
                && !player.isInWater() && player.isAlive();
    }

    private Vec3 center(Vec3 foot, double time) {
        return SilkSurface.world(foot.add(0,height*0.5,0),time);
    }

    public double progress(Vec3 feet) {
        return Math.clamp((feet.y-start.y)/span,0,1);
    }

    private void shape(Player player, double time) {
        Vec3 axis = center(end,time).subtract(center(start,time)).normalize();
        // Sample inside the gap, independently of which road is below the
        // player's storage position. A wider road shifts the roll midpoint.
        Vec3 mean = Vec3.ZERO;
        for (double u : new double[]{0.25,0.5,0.75}) {
            Vec3 force = SilkGravity.acceleration(player,path(u,time),time);
            mean = mean.add(force.scale(u==0.5 ? 0.5 : 0.25));
        }
        double along = mean.dot(axis);
        rollBias = Math.clamp(along*1.7,-0.085,0.085);
        Vec3 lateral = mean.subtract(axis.scale(along));
        double duration = span/0.36;
        double displacement = Math.min(0.65,lateral.length()*duration*duration/16);
        bend = lateral.normalize().scale(displacement);
    }

    private Vec3 path(double u, double time) {
        return center(start,time).lerp(center(end,time),u)
                .add(momentum.scale(span/0.42).subtract(carry).scale(u*(1-u)*(1-2*u)))
                .add(bend.scale(16*u*u*(1-u)*(1-u)));
    }

    public double nextSpeed(Player player, double distance, double speed, double time) {
        double u = Math.clamp(distance/span,0,1);
        Vec3 force = SilkGravity.acceleration(player,path(u,time),time);
        Vec3 tangent = path(u+0.001,time).subtract(path(u-0.001,time)).normalize();
        // Integrate the component along the crossing. Limit braking so an ordinary
        // jump can clear the saddle, even if one road is much wider than the other.
        double brake = 0.085/span;
        double cap = Math.clamp(span/17,0.20,0.58);
        return Math.clamp(speed+Math.clamp(force.dot(tangent),-brake,0.035),0.16,cap);
    }

    public static Quaternionf orientation(Frame f) {
        return new Quaternionf().setFromNormalized(new Matrix3f().setColumn(0,f.right().toVector3f())
                .setColumn(1,f.up().toVector3f()).setColumn(2,f.forward().toVector3f())).normalize();
    }

    public static Frame basis(Vec3 center, Quaternionf q) {
        return new Frame(center,new Vec3(q.transformPositiveX(new Vector3f())),
                new Vec3(q.transformPositiveY(new Vector3f())),new Vec3(q.transformPositiveZ(new Vector3f())));
    }

    public Frame pose(double progress, double eyeHeight, double time) {
        Frame a = SilkSurface.frame(start.x,start.z,time);
        Frame b = SilkSurface.frame(end.x,end.z,time);
        double roll = progress+4*rollBias*progress*(1-progress);
        double blend = roll*roll*(3-2*roll);
        // Roll about the shared longitudinal direction of the two ribbons.
        // A world Z half-turn would introduce a yaw snap on oblique pairs.
        var pair=SilkSurface.layout().at(start.x,start.z);
        Vec3 along=a.global(new Vec3(-pair.s(),0,pair.c())).normalize();
        float angle=(float)Math.copySign(Math.PI*0.5,pair.across(end.x,end.z));
        Quaternionf halfTurn=new Quaternionf().rotationAxis(angle,along.toVector3f()).mul(orientation(a));
        Quaternionf q = blend < 0.5 ? orientation(a).slerp(halfTurn,(float)(2*blend))
                : halfTurn.slerp(orientation(b),(float)(2*blend-1));
        // A Hermite arc carries tangential momentum through the turn.
        Vec3 center = path(progress,time);
        Vec3 offset = SilkSurface.world(start.add(0,eyeHeight,0),time).subtract(center(start,time));
        Vec3 target = SilkSurface.world(end.add(0,eyeHeight,0),time).subtract(center(end,time));
        Vec3 local = a.local(offset).lerp(b.local(target),blend);
        return basis(center.add(basis(Vec3.ZERO,q).global(local)),q);
    }
}
