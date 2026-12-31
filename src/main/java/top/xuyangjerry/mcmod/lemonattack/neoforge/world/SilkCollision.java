package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import java.util.ArrayList;

/** Continuous collision in the space seen by the camera. A short stack of
 * overlapping spheres follows local up, including on walls and undersides. */
final class SilkCollision {
    private static final double SKIN = 0.002;
    private static final Direction[] FACES = Direction.values();
    private final ArrayList<Triangle> faces = new ArrayList<>();
    private final double time;
    private final Vec3 middle;
    private final double extent;

    record Contact(double fraction, Vec3 normal, BlockPos block) {}
    record Result(Vec3 center, Vec3 velocity, Vec3 support, BlockPos block) {}

    static boolean loaded(Player player,Vec3 start,Vec3 motion) {
        // Wait only for chunks intersecting the immediate physical sweep.
        // Without this check a fast fall can cross a pending remote sheet.
        boolean[] ready={true};
        SilkSpatial.query(start.add(motion.scale(0.5)),Vec3.ZERO,2+motion.length()*0.5,(x,z)->{
            if (player.level().getChunkSource().getChunkNow(x,z)==null) ready[0]=false;
        });
        return ready[0];
    }

    static boolean loaded(Player player,Vec3 delta) {
        double x=player.getX(), z=player.getZ();
        // Only gate the local sweep, never the entire remote fold search.
        int minX=Mth.floor(x+Math.min(0,delta.x)-1.5)>>4;
        int maxX=Mth.floor(x+Math.max(0,delta.x)+1.5)>>4;
        int minZ=Mth.floor(z+Math.min(0,delta.z)-1.5)>>4;
        int maxZ=Mth.floor(z+Math.max(0,delta.z)+1.5)>>4;
        for(int i=minX;i<=maxX;i++) for(int j=minZ;j<=maxZ;j++)
            if(player.level().getChunkSource().getChunkNow(i,j)==null) return false;
        return true;
    }

    SilkCollision(Player player, Vec3 start, Vec3 velocity, double time) {
        this.time = time;
        middle = start.add(velocity.scale(0.5));
        extent = velocity.length()*0.5+player.getBbHeight()*0.5+2.0;
        var level = player.level();
        var context = CollisionContext.of(player);
        var pos = new BlockPos.MutableBlockPos();
        var neighbor = new BlockPos.MutableBlockPos();
        var visited=new LongOpenHashSet();
        SilkSpatial.Visitor scan=(cx,cz)->{
            if (!visited.add(ChunkPos.asLong(cx,cz))) return;
            var chunk=level.getChunkSource().getChunkNow(cx,cz);
            if (chunk==null || chunk.isYSpaceEmpty(level.getMinBuildHeight(),level.getMaxBuildHeight()-1)) return;
            for (int layer=0;layer<SilkTerrain.LAYERS;layer++) {
                int datum=SilkTerrain.datum(layer);
                int minY=SilkTerrain.minY(layer,level.getMinBuildHeight());
                int maxY=SilkTerrain.maxY(layer,level.getMaxBuildHeight());
                if (chunk.isYSpaceEmpty(minY,maxY)) continue;
                for (int x=cx*16;x<cx*16+16;x++) for (int z=cz*16;z<cz*16+16;z++) {
                    int high = Math.min(maxY,chunk.getHeight(SilkTerrain.HEIGHTMAP,x,z));
                    if (high<minY) continue;
                    // Project the sweep onto this column to restrict the shape queries.
                    Vec3 base = SilkSurface.layer(x+0.5,z+0.5,layer);
                    Vec3 axis = SilkSurface.world(new Vec3(x+0.5,datum+1,z+0.5),time).subtract(base);
                    Vec3 rel = middle.subtract(base);
                    double depth = rel.dot(axis)/Math.max(1e-6,axis.lengthSqr());
                    double bound = (extent+3)*1.7;
                    if (rel.subtract(axis.scale(depth)).lengthSqr()>bound*bound) continue;
                    int low = Math.max(minY,Mth.floor(datum+depth-bound));
                    high = Math.min(high,Mth.ceil(datum+depth+bound));
                    for (int y=low;y<=high;y++) {
                        pos.set(x,y,z);
                        var state = chunk.getBlockState(pos);
                        if (state.isAir()) continue;
                        var shape = state.getCollisionShape(level,pos,context);
                        if (shape.isEmpty()) continue;
                        boolean full = shape==Shapes.block();
                        for (AABB box : shape.toAabbs()) {
                            for (Direction face : FACES) {
                                neighbor.setWithOffset(pos,face);
                                if (full && level.hasChunkAt(neighbor) &&
                                        level.getBlockState(neighbor).isCollisionShapeFullBlock(level,neighbor)) continue;
                                quad(pos,box,face);
                            }
                        }
                    }
                }
            }
        };
        SilkSpatial.query(middle,Vec3.ZERO,extent,scan);
        // The index covers the generated road bands. Include local
        // builds well above or below it just as the pick ray does.
        int pad=Mth.ceil(2*extent+2);
        for (int x=(Mth.floor(player.getX())-pad)>>4;x<=(Mth.floor(player.getX())+pad)>>4;x++)
            for (int z=(Mth.floor(player.getZ())-pad)>>4;z<=(Mth.floor(player.getZ())+pad)>>4;z++)
                scan.visit(x,z);
    }

    private void quad(BlockPos pos,AABB box,Direction face) {
        var q=SilkQuad.face(pos,box,face).mapped(time);
        if (middle.distanceToSqr(q.a())>(extent+5)*(extent+5)) return;
        BlockPos block=pos.immutable();
        faces.add(new Triangle(q.a(),q.b(),q.c(),block));
        faces.add(new Triangle(q.a(),q.c(),q.d(),block));
    }

    private record Triangle(Vec3 a,Vec3 b,Vec3 c,BlockPos block) {
        // Closest point on the closed triangle, including its vertices/edges.
        Vec3 closest(Vec3 p) {
            Vec3 ab=b.subtract(a), ac=c.subtract(a), ap=p.subtract(a);
            double d1=ab.dot(ap), d2=ac.dot(ap);
            if (d1<=0 && d2<=0) return a;
            Vec3 bp=p.subtract(b);
            double d3=ab.dot(bp), d4=ac.dot(bp);
            if (d3>=0 && d4<=d3) return b;
            double vc=d1*d4-d3*d2;
            if (vc<=0 && d1>=0 && d3<=0) return a.lerp(b,d1/(d1-d3));
            Vec3 cp=p.subtract(c);
            double d5=ab.dot(cp), d6=ac.dot(cp);
            if (d6>=0 && d5<=d6) return c;
            double vb=d5*d2-d1*d6;
            if (vb<=0 && d2>=0 && d6<=0) return a.lerp(c,d2/(d2-d6));
            double va=d3*d6-d5*d4;
            if (va<=0 && d4>=d3 && d5>=d6) return b.lerp(c,(d4-d3)/(d4-d3+d5-d6));
            double inv=1/(va+vb+vc);
            return a.add(ab.scale(vb*inv)).add(ac.scale(vc*inv));
        }

        Contact hit(Vec3 start,Vec3 velocity,double radius,double max) {
            // Conservative advancement along separating planes. Each step
            // is a lower bound on the first impact, regardless of speed.
            double u=0;
            for (int i=0;i<16 && u<=max;i++) {
                Vec3 p=start.add(velocity.scale(u));
                Vec3 diff=p.subtract(closest(p));
                double distance=diff.length();
                if (distance<1e-9) return new Contact(u,velocity.normalize().scale(-1),block);
                Vec3 normal=diff.scale(1/distance);
                double approach=-velocity.dot(normal);
                if (approach<=1e-8) return null;
                if (distance-radius<=1e-6) return new Contact(u,normal,block);
                u+=(distance-radius)/approach;
            }
            return null;
        }
    }

    Contact sweep(Vec3 center,Vec3 velocity,Vec3 up,double height,double radius) {
        double half=Math.max(0,height*0.5-radius);
        int count=(int)Math.ceil(2*half/radius);
        Contact first=null;
        for (int i=0;i<=count;i++) {
            Vec3 start=center.add(up.scale(count==0?0:half*(2.0*i/count-1)));
            for (Triangle tri : faces) {
                Contact contact=tri.hit(start,velocity,radius,first==null ? 1 : first.fraction);
                if (contact!=null && (first==null || contact.fraction<first.fraction)) first=contact;
            }
        }
        return first;
    }

    static Vec3 slide(Vec3 velocity,Vec3 normal) {
        return velocity.subtract(normal.scale(Math.min(0,velocity.dot(normal))));
    }

    // A gliding player is nearly spherical. Determine the landing surface
    // at impact, even if the player approached it upside down in one tick.
    Result glide(Player player,Vec3 center,Vec3 motion,Vec3 up,double height,double radius) {
        return resolve(center,motion,up,height,radius,false,player);
    }

    Result move(Vec3 center,Vec3 motion,Vec3 up,double height,double radius,boolean snap) {
        return resolve(center,motion,up,height,radius,snap,null);
    }

    private Result resolve(Vec3 center,Vec3 motion,Vec3 up,double height,double radius,boolean snap,Player glider) {
        Vec3 velocity=motion, remaining=velocity, support=null;
        BlockPos block=null;
        for (int i=0;i<5 && remaining.lengthSqr()>1e-12;i++) {
            Contact hit=sweep(center,remaining,up,height,radius);
            if (hit==null) {
                center=center.add(remaining);
                break;
            }
            center=center.add(remaining.scale(hit.fraction)).add(hit.normal.scale(SKIN));
            if (glider!=null) {
                // Re-evaluate each impact, including a second face reached
                // after sliding past a wall. Camera roll can lag the surface.
                Vec3 normal=SilkGravity.sample(glider,center,hit.normal,time).up();
                Vec3 landingAxis=normal.lengthSqr()>0.5 ? normal : up;
                if (hit.normal.dot(landingAxis)>0.42)
                    return new Result(center,slide(velocity,hit.normal),hit.normal,hit.block);
            } else if (hit.normal.dot(up)>0.52) {
                support=hit.normal;
                block=hit.block;
            }
            remaining=slide(remaining,hit.normal).scale(1-hit.fraction);
            velocity=slide(velocity,hit.normal);
        }
        if (snap && support==null && motion.dot(up)<=0.08) {
            Vec3 down=up.scale(-0.24);
            Contact hit=sweep(center,down,up,height,radius);
            if (hit!=null && hit.normal.dot(up)>0.48) {
                center=center.add(down.scale(hit.fraction)).add(hit.normal.scale(SKIN));
                block=hit.block;
                support=hit.normal;
                velocity=slide(velocity,support);
            }
        }
        return new Result(center,velocity,support,block);
    }
}
