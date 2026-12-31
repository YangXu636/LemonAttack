package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ChunkPos;

/** All rotations are local. A point can move horizontally by at most the
 * lane offset, the banked rise, the tapered width and its ten-block depth.
 * Cache both axes, keyed by absolute chunk coordinates and layout identity. */
final class SilkSpatial {
    private SilkSpatial() {}
    private static final int PAD=192;
    private record Bound(long key,SilkLayout layout,Vec3 center,double radius,Vec3 high,Vec3 low) {
        Vec3 at(int layer) { return layer==0 ? center : layer==1 ? high : low; }
    }
    private static final ThreadLocal<Bound[]> CACHE=ThreadLocal.withInitial(()->new Bound[32768]);

    interface LayerVisitor { void visit(int x,int z,int layer); }
    interface Visitor { void visit(int x,int z); }

    private static Bound bound(int x,int z,SilkLayout layout,Bound[] cache) {
        long key=ChunkPos.asLong(x,z);
        int slot=(x&255)+256*(z&127);
        Bound b=cache[slot];
        if (b!=null && b.key==key && b.layout==layout) return b;
        int px=x*16+8,pz=z*16+8;
        var p=layout.at(px,pz);
        boolean bend=Math.abs(Math.abs(p.across(px,pz))-SilkLayout.LANE)<101
                && Math.abs(p.along(px,pz))<SilkLayout.BEND+13;
        Vec3 center=layout.mesh(px,64,pz);
        // At a roll the chunk centre can be in the empty taper even
        // when an outer column lies on the inverted strip.
        double radius=bend ? 61 : layout.rolledChunk(px,pz) ? 88 : 27;
        return cache[slot]=new Bound(key,layout,center,radius,
                extra(layout,px,pz,1),extra(layout,px,pz,2));
    }

    private static Vec3 extra(SilkLayout map,int x,int z,int layer) {
        // A half chunk diagonal plus the widest road and one voxel.
        return map.strand(layer).distance(x,z)<=23 ? map.surface(x,z,layer) : null;
    }

    static double distance(int x,int z,Vec3 eye) {
        Bound bounds=bound(x,z,SilkSurface.layout(),CACHE.get());
        double min=bounds.center.distanceToSqr(eye);
        if (bounds.high!=null) min=Math.min(min,bounds.high.distanceToSqr(eye));
        if (bounds.low!=null) min=Math.min(min,bounds.low.distanceToSqr(eye));
        return Math.sqrt(min);
    }

    static void query(Vec3 eye,Vec3 descent,double radius,Visitor visitor) {
        scan(eye,descent,radius,visitor,null);
    }

    static void layers(Vec3 eye,Vec3 descent,double radius,LayerVisitor visitor) {
        scan(eye,descent,radius,null,visitor);
    }

    private static void scan(Vec3 eye,Vec3 descent,double radius,Visitor chunk,LayerVisitor visit) {
        var layout=SilkSurface.layout();
        Bound[] cache=CACHE.get();
        Vec3 end=eye.add(descent);
        int x0=Mth.floor(Math.min(eye.x,end.x)-radius-PAD)>>4;
        int x1=Mth.floor(Math.max(eye.x,end.x)+radius+PAD)>>4;
        int z0=Mth.floor(Math.min(eye.z,end.z)-radius-PAD)>>4;
        int z1=Mth.floor(Math.max(eye.z,end.z)+radius+PAD)>>4;
        double length=descent.lengthSqr();
        for (int z=z0;z<=z1;z++) for (int x=x0;x<=x1;x++) {
            Bound b=bound(x,z,layout,cache);
            for (int layer=0;layer<SilkTerrain.LAYERS;layer++) {
                Vec3 point=b.at(layer);
                if (point==null) continue;
                double dx=point.x-eye.x,dy=point.y-eye.y,dz=point.z-eye.z;
                double u=length==0 ? 0 : Math.clamp((dx*descent.x+dy*descent.y+dz*descent.z)/length,0,1);
                dx-=u*descent.x;
                dy-=u*descent.y;
                dz-=u*descent.z;
                double r=radius+(layer==0 ? b.radius : 30);
                if (dx*dx+dy*dy+dz*dz>r*r) continue;
                if (chunk!=null) {
                    chunk.visit(x,z);
                    break;
                }
                visit.visit(x,z,layer);
            }
        }
    }
}
