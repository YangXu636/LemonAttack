package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import java.util.function.Consumer;

/** Keep the vanilla neighborhood intact. A separate, possibly disconnected
 * set covers strips that fold back into the same visual neighborhood. */
public final class SilkTracking implements ChunkTrackingView {
    private final ChunkTrackingView.Positioned local;
    private final Vec3 projected;
    private final Vec3 descent;
    private final LongOpenHashSet extra=new LongOpenHashSet();
    private final LongOpenHashSet visible=new LongOpenHashSet();

    public SilkTracking(ChunkPos center,int distance) {
        this(center,distance,SilkSurface.surface(center.getMiddleBlockX(),center.getMiddleBlockZ(),0));
    }

    public SilkTracking(ChunkPos center,int distance,Vec3 projected) {
        this(center,distance,projected,Vec3.ZERO);
    }

    // At the proxy floor the server no longer knows the exact inverse Y.
    // The extrusion is linear in Y. Cover the segment down to the mapped
    // floor without asking the client to supply arbitrary load positions.
    public static Vec3 descent(Vec3 eye,Vec3 projected,int floor) {
        if (eye.y>floor+20) return Vec3.ZERO;
        Vec3 down=SilkSurface.world(eye.add(0,-1,0),0).subtract(projected).normalize();
        double length=down.y<0 ? Math.clamp((projected.y-floor)/-down.y,0,384) : 384;
        return down.scale(length);
    }

    public SilkTracking(ChunkPos center,int distance,Vec3 projected,Vec3 descent) {
        this.projected=projected;
        this.descent=descent;
        local=new ChunkTrackingView.Positioned(center,distance);
        // The inverse chart is centered on the eye, even if the player
        // proxy is thousands of blocks away on a different sheet.
        SilkSpatial.query(projected,descent,distance*16+16,(x,z)->{
            if (local.contains(x,z,false)) return;
            visible.add(ChunkPos.asLong(x,z));
            include(x,z);
            include(x-1,z);
            include(x+1,z);
            include(x,z-1);
            include(x,z+1);
        });
    }

    private void include(int x,int z) {
        if (!local.contains(x,z)) extra.add(ChunkPos.asLong(x,z));
    }

    public boolean matches(ChunkPos center,int distance,Vec3 eye,Vec3 down) {
        return local.center().equals(center) && local.viewDistance()==distance
                && projected.distanceToSqr(eye)<12*12 && descent.distanceToSqr(down)<12*12;
    }

    // Scheduling only. Keep the real ticket level at the outermost ring
    // so a remote strip never expands into a second vanilla view square.
    public int priority(long key,int vanilla) {
        if (!extra.contains(key)) return vanilla;
        double d=SilkSpatial.distance(ChunkPos.getX(key),ChunkPos.getZ(key),projected);
        return Math.min(vanilla,1+(int)(d/16));
    }

    public interface Sources {
        void lemonattack$view(SilkTracking view,boolean add);
        int lemonattack$priority(long key,int vanilla);
        void lemonattack$range(int distance);
        void lemonattack$source(long chunk,boolean add);
    }

    // Reference counting belongs to the level's player ticket tracker:
    // different players can see the same remote strip from either side.
    public static void change(Sources sources,ChunkTrackingView old,ChunkTrackingView next) {
        if (old instanceof SilkTracking before) {
            sources.lemonattack$view(before,false);
            for (var it=before.extra.iterator();it.hasNext();) {
                long key=it.nextLong();
                if (!(next instanceof SilkTracking after) || !after.extra.contains(key))
                    sources.lemonattack$source(key,false);
            }
        }
        if (next instanceof SilkTracking after) {
            sources.lemonattack$view(after,true);
            for (var it=after.extra.iterator();it.hasNext();) {
                long key=it.nextLong();
                if (!(old instanceof SilkTracking before) || !before.extra.contains(key))
                    sources.lemonattack$source(key,true);
            }
        }
    }

    @Override public boolean contains(int x,int z,boolean border) {
        return local.contains(x,z,border) || (border ? extra : visible).contains(ChunkPos.asLong(x,z));
    }

    @Override public void forEach(Consumer<ChunkPos> action) {
        local.forEach(action);
        for (var it=extra.iterator();it.hasNext();) action.accept(new ChunkPos(it.nextLong()));
    }
}
