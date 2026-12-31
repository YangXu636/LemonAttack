package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;

/** Integrate the smooth road and rim separately for each fold. Collision
 * triangles never determine the gravity or camera orientation. */
public final class SilkGravity {
    private static final double HALF = SilkTerrain.HALF;
    private static final int RANGE = 48;
    private static final Direction[] SIDES = {Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH};

    private static double smooth(double u) {
        u=Math.clamp(u,0,1);
        return u*u*(3-2*u);
    }

    private SilkGravity() {}

    static double strength(double clearance) {
        double ratio = HALF/(HALF+Math.max(0,clearance));
        double end = Math.clamp((RANGE-clearance)/12,0,1);
        return ratio*ratio*end*end*(3-2*end);
    }

    static Vec3 limit(Vec3 sum) {
        return sum.scale(1/Math.max(1,sum.length()));
    }

    private static final class Sheet {
        final int x,z,layer;
        double nearest = Double.POSITIVE_INFINITY;
        double minSquare = Double.POSITIVE_INFINITY;
        Vec3 pull = Vec3.ZERO;
        Vec3 rim = Vec3.ZERO;
        Vec3 cap = Vec3.ZERO;
        Vec3 anchor = Vec3.ZERO;
        double edgeDistance=Double.POSITIVE_INFINITY;
        double excess, outside, rimWeight;
        // For a strip narrower than the filter, its opposite boundaries
        // cancel. Retain a one-sided estimate for those thin features.
        Vec3 visible=Vec3.ZERO;
        double visibleOutside, visibleWeight;

        Sheet(int x,int z,int layer) { this.x=x; this.z=z; this.layer=layer; }

        void add(Vec3 delta, double distance, double area) {
            double square = delta.lengthSqr();
            // Stable Gaussian average. Suppress the discrete grid without
            // smearing the direction around the end of a ribbon.
            if (square<minSquare) {
                pull = pull.scale(Math.exp((square-minSquare)*0.16));
                minSquare = square;
            }
            pull = pull.add(delta.scale(area*Math.exp((minSquare-square)*0.16)));
            nearest = Math.min(nearest,distance);
        }

        void surface(Vec3 normal, Vec3 delta, double distance) {
            double w=Math.exp(-0.12*distance*distance);
            cap=cap.add(normal.scale(w));
            anchor=anchor.add(delta.scale(w));
        }

        // Integrate the oriented area of a strip of the continuous side.
        // A staircase of grid-aligned rim segments contributes ONE averaged
        // normal. Project onto the thickness axis before weighting so a
        // jump away from the wall cannot pull the view toward its midline.
        void edge(Vec3 offset, Vec3 axis, Vec3 tangent, Vec3 outward) {
            double height=axis.length();
            Vec3 vertical=axis.normalize();
            double axial=offset.dot(vertical);
            Vec3 lateral=offset.subtract(vertical.scale(axial));
            double over=Math.max(0,Math.abs(axial)-height);
            Vec3 area=tangent.cross(vertical);
            if (area.dot(outward)<0) area=area.scale(-1);
            double facing=lateral.dot(area.normalize());
            double square=lateral.lengthSqr()+over*over;
            // Accumulate BOTH orientations of a stair before testing visibility.
            // Filtering by each segment's facing angle biases the normal as
            // the player moves away from a diagonal wall.
            double w=Math.exp(-0.12*square);
            rim=rim.add(area.scale(w));
            rimWeight+=area.length()*w;
            excess+=over*area.length()*w;
            outside+=facing*area.length()*w;
            double front=w*smooth(facing/0.45);
            visible=visible.add(area.scale(front));
            visibleOutside+=facing*area.length()*front;
            visibleWeight+=area.length()*front;
            edgeDistance=Math.min(edgeDistance,Math.sqrt(square));
        }

        Vec3 normal() {
            Vec3 top=cap.normalize();
            if (top.dot(anchor)>0) top=top.scale(-1);
            if (rimWeight<1e-5) return top;
            double narrow=1-smooth((rim.length()/rimWeight-0.25)/0.35);
            Vec3 side=rim.lerp(visible,narrow).normalize();
            double away=Math.max(0,(1-narrow)*outside/rimWeight
                    +narrow*visibleOutside/Math.max(1e-8,visibleWeight));
            double above=excess/rimWeight;
            // A turn farther along the ribbon can face the observer even
            // while the observer is standing squarely on top of the road.
            // Reject those distant rims before computing the roll.
            double amount=smooth((8-edgeDistance)/3)*smooth(rimWeight/0.12)*smooth(away/0.4)
                    *smooth((nearest+2.4-edgeDistance)/1.1);
            if (above>0) amount*=1-smooth(above/(above+away+0.001));
            return top.lerp(side,amount).normalize();
        }

        Vec3 field(Vec3 normal) {
            Vec3 direction=pull.normalize();
            if (normal.lengthSqr()>0.5)
                direction=direction.lerp(normal.scale(-1),smooth((7-nearest)/4)).normalize();
            return direction.scale(strength(nearest));
        }
    }

    private static final class Field {
        final ArrayList<Sheet> sheets = new ArrayList<>();
        final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        final Vec3 observer;
        final double time;

        final Vec3 halfAxis;
        final double radius;

        Field(Vec3 observer, double time, Vec3 halfAxis, double radius) {
            this.observer=observer;
            this.time=time;
            this.halfAxis=halfAxis;
            this.radius=radius;
        }

        void patch(LevelChunk chunk,int x,int z,double area,int layer) {
            int top = SilkTerrain.top(chunk,pos,x,z,layer);
            if (top==SilkTerrain.EMPTY) return;
            double mid = top-HALF;
            // Only intact material at the mass layer counts. Thin ledges and
            // placed blocks use their actual remaining thickness.
            if (!chunk.getBlockState(pos.set(x,top-SilkTerrain.CORE_DEPTH,z)).isCollisionShapeFullBlock(chunk.getLevel(),pos))
                mid = top-0.5;
            Vec3 source = SilkSurface.world(new Vec3(x+0.5,mid,z+0.5),time);
            Vec3 delta = source.subtract(observer);
            if (delta.lengthSqr()>(RANGE+SilkTerrain.THICKNESS)*(RANGE+SilkTerrain.THICKNESS)) return;
            Vec3 axis = SilkSurface.world(new Vec3(x+0.5,top,z+0.5),time).subtract(source);
            // Estimate distance from the player's capsule to a capped column.
            // Its half-block footprint only widens the sides, never the roof.
            double length = Math.max(1e-8,axis.length());
            Vec3 unit = axis.scale(1/length);
            double axial = delta.dot(unit);
            Vec3 radial = delta.subtract(unit.scale(axial));
            double width = radial.length();
            Vec3 gap = unit.scale(axial-Math.clamp(axial,-length,length));
            if (width>0.5) gap=gap.add(radial.scale(1-0.5/width));
            double distance = gap.length();
            double reach = radius+Math.abs(halfAxis.dot(gap))/Math.max(1e-8,distance);
            double clearance = Math.max(0,distance-reach);
            // Choose a nearby mode of the surface, not a chunk-grid bucket.
            // The two sides of a fold are far apart in storage coordinates.
            Sheet sheet=null;
            for (Sheet candidate : sheets) {
                if (candidate.layer==layer && Math.abs(candidate.x-x)<=64 && Math.abs(candidate.z-z)<=96) {
                    sheet=candidate;
                    break;
                }
            }
            if (sheet==null) {
                sheet=new Sheet(x,z,layer);
                sheets.add(sheet);
            }
            sheet.add(delta,clearance,area);
            if (mid==top-HALF && distance<10) {
                Vec3 normal=SilkSurface.frame(new Vec3(x+0.5,top,z+0.5),time).up();
                sheet.surface(normal,delta,distance);
                walls(chunk,sheet,x,top,z,source);
            }
        }

        private void walls(LevelChunk chunk,Sheet sheet,int x,int top,int z,Vec3 inside) {
            var level=chunk.getLevel();
            for (Direction side : SIDES) {
                int dx=side.getStepX(), dz=side.getStepZ();
                pos.set(x+dx,top-SilkTerrain.CORE_DEPTH,z+dz);
                // A one-block step between roads is not a full-height rim.
                if (!level.hasChunkAt(pos) || level.getBlockState(pos).isCollisionShapeFullBlock(level,pos)) continue;
                int sx=x+Math.max(0,dx), sz=z+Math.max(0,dz);
                int ex=sx+Math.abs(dz), ez=sz+Math.abs(dx);
                // Differentiate the mapped sheet at the projected height,
                // independent of the individual voxel faces at that height.
                double mx=(sx+ex)*0.5, mz=(sz+ez)*0.5;
                Vec3 mass=SilkSurface.world(new Vec3(mx,top-HALF,mz),time);
                Vec3 axis=SilkSurface.world(new Vec3(mx,top,mz),time).subtract(mass);
                Vec3 offset=observer.subtract(mass);
                double u=Math.clamp(offset.dot(axis)/Math.max(1e-8,axis.lengthSqr()),-1,1);
                double y=top-HALF+u*HALF;
                Vec3 tangent=SilkSurface.world(new Vec3(ex,y,ez),time)
                        .subtract(SilkSurface.world(new Vec3(sx,y,sz),time));
                sheet.edge(offset,axis,tangent,mass.subtract(inside));
            }
        }
    }

    record Reading(Vec3 force,Vec3 up,double clearance) {}

    static Vec3 sample(Level level, Vec3 observer, double time) {
        return sample(level,observer,time,Vec3.ZERO,0).force();
    }

    static Reading sample(Player player, Vec3 observer, Vec3 up, double time) {
        double radius=player.getBbWidth()*0.5;
        return sample(player.level(),observer,time,up.scale(Math.max(0,player.getBbHeight()*0.5-radius)),radius);
    }

    private static Reading sample(Level level, Vec3 observer, double time, Vec3 halfAxis, double radius) {
        Field field = new Field(observer,time,halfAxis,radius);
        SilkSpatial.layers(observer,Vec3.ZERO,RANGE+3,(ix,iz,layer)->{
            var chunk = level.getChunkSource().getChunkNow(ix,iz);
            if (chunk==null || chunk.isYSpaceEmpty(SilkTerrain.bottom(layer),SilkTerrain.upper(layer)-1)) return;
            for (int x=ix*16;x<ix*16+16;x+=4) for (int z=iz*16;z<iz*16+16;z+=4) {
                double d = SilkSurface.layer(x+2,z+2,layer).distanceTo(observer);
                if (d>RANGE+18) continue;
                double coarse = Math.clamp((d-17)/11,0,1);
                coarse *= coarse*(3-2*coarse);
                if (coarse>0) field.patch(chunk,x+1,z+1,16*coarse,layer);
                if (coarse<1) for (int a=x;a<x+4;a++) for (int b=z;b<z+4;b++)
                    field.patch(chunk,a,b,1-coarse,layer);
            }
        });
        Vec3 sum = Vec3.ZERO;
        double clearance=Double.POSITIVE_INFINITY;
        Vec3 up=Vec3.ZERO;
        for (Sheet sheet : field.sheets) {
            Vec3 normal=sheet.normal();
            sum=sum.add(sheet.field(normal));
            if (sheet.nearest<clearance) {
                clearance=sheet.nearest;
                up=normal;
            }
        }
        return new Reading(limit(sum),up,clearance);
    }

    public static Vec3 acceleration(Player player, Vec3 observer, double time) {
        return sample(player.level(),observer,time).scale(player.getGravity());
    }
}
