package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.ChunkPos;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

/** Trace in camera space. Return storage-space coordinates for vanilla packets. */
final class SilkRay {
    private static final Direction[] FACES=Direction.values();
    private final Entity viewer;
    private final Vec3 start,ray,middle;
    private final double time,blocks,entities,radius;
    private final CollisionContext context;
    private final LongOpenHashSet visited=new LongOpenHashSet();
    private final BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
    private double nearest;
    private HitResult hit;

    SilkRay(Entity viewer,Vec3 start,Vec3 ray,double blocks,double entities,double time) {
        this.viewer=viewer;
        this.start=start;
        this.ray=ray.normalize();
        this.time=time;
        this.blocks=blocks;
        this.entities=entities;
        this.context=CollisionContext.of(viewer);
        nearest=Math.nextUp(Math.max(blocks,entities));
        middle=start.add(this.ray.scale(nearest/2));
        radius=nearest/2+2;
    }

    HitResult trace(Vec3 eye,Vec3 direction) {
        var end=eye.add(direction.scale(nearest));
        hit=BlockHitResult.miss(end,Direction.getNearest(direction.x,direction.y,direction.z),BlockPos.containing(end));
        SilkSpatial.query(middle,Vec3.ZERO,radius,this::chunk);
        // Include builds above and below the generated band near the proxy.
        int pad=Mth.ceil(radius*1.5);
        for (int x=(Mth.floor(eye.x)-pad)>>4;x<=(Mth.floor(eye.x)+pad)>>4;x++)
            for (int z=(Mth.floor(eye.z)-pad)>>4;z<=(Mth.floor(eye.z)+pad)>>4;z++) chunk(x,z);
        return hit;
    }

    private void chunk(int cx,int cz) {
        if (!visited.add(ChunkPos.asLong(cx,cz))) return;
        var level=viewer.level();
        var chunk=level.getChunkSource().getChunkNow(cx,cz);
        if (chunk==null) return;
        int x0=cx*16,z0=cz*16;
        // Entities are rendered as rigid bodies in their own tangent frame.
        if (entities>0) {
            var area=new AABB(x0,level.getMinBuildHeight(),z0,x0+16,level.getMaxBuildHeight(),z0+16);
            for (Entity e:level.getEntities(viewer,area,e->!e.isSpectator() && e.isPickable()
                    && !e.isPassengerOfSameVehicle(viewer))) {
                Vec3 origin=SilkSurface.world(e.position(),time);
                var basis=SilkSurface.frame(e.position(),time);
                Vec3 from=e.position().add(basis.local(start.subtract(origin)));
                var box=e.getBoundingBox().inflate(e.getPickRadius());
                var point=box.contains(from) ? from : box.clip(from,from.add(basis.local(ray).scale(entities))).orElse(null);
                if (point!=null && point.distanceTo(from)<nearest) {
                    nearest=point.distanceTo(from);
                    hit=new EntityHitResult(e,point);
                }
            }
        }
        if (chunk.isYSpaceEmpty(level.getMinBuildHeight(),level.getMaxBuildHeight()-1)) return;
        for (int layer=0;layer<SilkTerrain.LAYERS;layer++) {
            int datum=SilkTerrain.datum(layer);
            int minY=SilkTerrain.minY(layer,level.getMinBuildHeight());
            int maxY=SilkTerrain.maxY(layer,level.getMaxBuildHeight());
            if (chunk.isYSpaceEmpty(minY,maxY)) continue;
            for (int x=x0;x<x0+16;x++) for (int z=z0;z<z0+16;z++) {
                // Each column is an exact unit-speed straight line in Y.
                Vec3 base=SilkSurface.layer(x+0.5,z+0.5,layer);
                Vec3 axis=SilkSurface.world(new Vec3(x+0.5,datum+1,z+0.5),time).subtract(base);
                Vec3 rel=middle.subtract(base);
                double depth=rel.dot(axis);
                double bound=radius+Math.abs(depth)*0.018;
                if (rel.subtract(axis.scale(depth)).lengthSqr()>bound*bound) continue;
                int low=Math.max(minY,Mth.floor(datum+depth-bound));
                int high=Math.min(maxY,Mth.floor(datum+depth+bound));
                for (int y=low;y<=high;y++) {
                    // Reject blocks outside the ray capsule before mapping 24
                    // face vertices. Include shear and high-altitude stretching.
                    Vec3 delta=base.add(axis.scale(y+0.5-datum)).subtract(start);
                    double along=Math.clamp(delta.dot(ray),0,Math.min(nearest,blocks));
                    double margin=1.7+Math.abs(y-datum)*0.018;
                    if (delta.subtract(ray.scale(along)).lengthSqr()>margin*margin) continue;
                    pos.set(x,y,z);
                    var state=chunk.getBlockState(pos);
                    if (state.isAir()) continue;
                    var shape=state.getShape(level,pos,context);
                    for (AABB box:shape.toAabbs()) for (Direction face:FACES) {
                        var q=SilkQuad.face(pos,box,face);
                        var w=q.mapped(time);
                        triangle(face,w.a(),w.b(),w.c(),q.a(),q.b(),q.c());
                        triangle(face,w.a(),w.c(),w.d(),q.a(),q.c(),q.d());
                    }
                }
            }
        }
    }

    // Two-sided Moller-Trumbore. Barycentric weights also give the exact
    // point on the unwarped block face, including partial shapes.
    private void triangle(Direction face,Vec3 a,Vec3 b,Vec3 c,Vec3 pa,Vec3 pb,Vec3 pc) {
        Vec3 ab=b.subtract(a),ac=c.subtract(a),cross=ray.cross(ac);
        double det=ab.dot(cross);
        if (Math.abs(det)<1e-10) return;
        Vec3 offset=start.subtract(a);
        double u=offset.dot(cross)/det;
        if (u< -1e-8 || u>1+1e-8) return;
        Vec3 normal=offset.cross(ab);
        double v=ray.dot(normal)/det;
        if (v< -1e-8 || u+v>1+1e-8) return;
        double distance=ac.dot(normal)/det;
        if (distance<0 || distance>blocks || distance>=nearest) return;
        nearest=distance;
        Vec3 point=pa.add(pb.subtract(pa).scale(u)).add(pc.subtract(pa).scale(v));
        hit=new BlockHitResult(point,face,pos.immutable(),false);
    }
}
