package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class SilkSurface {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("lemonattack", "silk");

    private SilkSurface() {}

    public static boolean active(Level level) {
        return level != null && ID.equals(level.dimension().location());
    }

    public static long starSeed() {
        return SilkSeed.mix(layout().salt^0x53544152534cL);
    }

    public static float phase(Level level, float partial) {
        // The geometry is stationary. Free-flight velocity has a fixed reference.
        return 0;
    }

    // One silk dimension per server. Only a derived noise salt is sent to clients.
    private static volatile SilkLayout layout=new SilkLayout(0);
    private static final ThreadLocal<SilkLayout> testLayout=new ThreadLocal<>();
    static SilkLayout layout() {
        var override=testLayout.get();
        return override==null ? layout : override;
    }

    static void withLayout(SilkLayout value,Runnable check) {
        testLayout.set(value);
        try { check.run(); }
        finally { testLayout.remove(); }
    }
    static void bind(long salt) {
        if (layout.salt!=salt) layout=new SilkLayout(salt);
    }

    public static void load(net.neoforged.neoforge.event.level.LevelEvent.Load event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel level && active(level))
            bind(salt(level.getChunkSource().randomState()));
    }

    static long salt(net.minecraft.world.level.levelgen.RandomState state) {
        var key=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.NOISE,ID);
        return Double.doubleToLongBits(state.getOrCreateNoise(key).getValue(31,17,57));
    }

    static Vec3 chart(Vec3 w,double t) {
        return new Vec3(w.x,64,w.z);
    }

    private static Vec3 mesh(double x,double y,double z,double t) {
        return layout().mesh(x,y,z);
    }

    public static Vec3 surface(double x, double z, double t) {
        return mesh(x,64,z,t);
    }

    public record Frame(Vec3 center, Vec3 right, Vec3 up, Vec3 forward) {
        public Vec3 local(Vec3 v) {
            return new Vec3(v.dot(right), v.dot(up), v.dot(forward));
        }

        public Vec3 global(Vec3 v) {
            return right.scale(v.x).add(up.scale(v.y)).add(forward.scale(v.z));
        }
    }

    public static Frame frame(double x, double z, double t) {
        return layerFrame(x,z,0);
    }

    public static Frame frame(Vec3 pos,double t) {
        return layerFrame(pos.x,pos.z,SilkTerrain.index(pos.y));
    }

    static Vec3 layer(double x,double z,int layer) {
        return layout().surface(x,z,layer);
    }

    private static Frame layerFrame(double x,double z,int layer) {
        Vec3 center=layer(x,z,layer);
        Vec3 right=layer(x+0.25,z,layer).subtract(layer(x-0.25,z,layer)).normalize();
        Vec3 along=layer(x,z+0.25,layer).subtract(layer(x,z-0.25,layer));
        Vec3 up = along.cross(right).normalize();
        return new Frame(center, right, up, right.cross(up));
    }

    public static Vec3 world(Vec3 point, double t) {
        return mesh(point.x,point.y,point.z,t);
    }

    public static Vec3 warp(Vec3 origin, Vec3 relative, double t) {
        Frame f = frame(origin,t);
        return f.local(world(origin.add(relative),t).subtract(world(origin,t)));
    }

    // Solve the inverse on one sheet at a time. A single inverse misses the far side of a fold.
    public static Vec3 inverse(Vec3 target, Vec3 guess, double t) {
        return inverseOn(target,guess,SilkTerrain.index(guess.y));
    }

    static Vec3 inverseOn(Vec3 target,Vec3 guess,int layer) {
        SilkLayout map=layout();
        Vec3 result=solve(map,target,guess,layer);
        // The empty taper outside an inverted ribbon can have a zero
        // Jacobian. Try the two neighbouring charts without switching a
        // solid hit to another layer or using an arbitrary far-away root.
        if (layer==0 && map.project(result.x,result.y,result.z,layer).distanceToSqr(target)>1e-6
                && map.buffer(guess.x,guess.z)) {
            double best=Double.POSITIVE_INFINITY;
            for (int k=0;k<8;k++) {
                double d=k<4 ? 3 : 9;
                if ((k&2)!=0) d=-d;
                Vec3 seed=(k&1)==0 ? guess.add(0,0,d) : guess.add(d,0,0);
                Vec3 p=solve(map,target,seed,layer);
                double distance=p.distanceToSqr(guess);
                if (distance<best && distance<32*32 && map.project(p.x,p.y,p.z,layer).distanceToSqr(target)<1e-6) {
                    result=p;
                    best=distance;
                }
            }
        }
        return result;
    }

    private static Vec3 solve(SilkLayout map,Vec3 target,Vec3 guess,int layer) {
        Vec3 p = guess;
        for (int i = 0; i < 7; i++) {
            Vec3 w = map.project(p.x,p.y,p.z,layer);
            Vec3 error = target.subtract(w);
            if (error.lengthSqr() < 1e-10) break;
            Vec3 a = map.project(p.x+0.02,p.y,p.z,layer).subtract(w).scale(50);
            Vec3 b = map.project(p.x,p.y+0.02,p.z,layer).subtract(w).scale(50);
            Vec3 c = map.project(p.x,p.y,p.z+0.02,layer).subtract(w).scale(50);
            double det = a.dot(b.cross(c));
            if (Math.abs(det) < 0.025) break;
            Vec3 step = new Vec3(error.dot(b.cross(c)), error.dot(c.cross(a)), error.dot(a.cross(b))).scale(1/det);
            p = p.add(step.scale(Math.min(1, 8/Math.max(0.001, step.length()))));
        }
        return p;
    }
}
