package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;

/** A 64-block window onto the same seeded graph used for density. */
record SilkRelief(Knot[] knots, Turn[] turns) {
    // Compact Hermite correction. Both the value and the gradient at a
    // control point are exact. The edge has three zero derivatives.
    record Knot(double x,double z,double height,Vec3 normal,
                double radius,double lift,double dx,double dz) {
        static Knot fit(double x,double z,double base,double gx,double gz,
                        double radius,double lift,Vec3 normal) {
            // Solve n dot (1, dh/dx, 0) = n dot (0, dh/dz, 1) = 0.
            return new Knot(x,z,base+lift,normal,radius,lift,
                    -normal.x/normal.y-gx,-normal.z/normal.y-gz);
        }

        boolean near(double px,double pz,double margin) {
            return radius>0 && Math.abs(px-x)<radius+margin && Math.abs(pz-z)<radius+margin;
        }
        double offset(double px,double pz) {
            double u=px-x,v=pz-z;
            double f=1-(u*u+v*v)/(radius*radius);
            if (f<=0) return 0;
            f*=f;
            return f*f*(lift+dx*u+dz*v);
        }
    }

    // A through knot has one free angle about the 3D tangent. Keep its
    // signed angle, including at pi, so opposing normals never cancel.
    record Turn(double x,double z,double c,double s,double length,double angle,Vec3 bow) {
        private static final double LEAD=58;

        static Turn create(SilkNetwork.Node a,SilkNetwork.Node b,long key) {
            double length=Math.sqrt(a.d2(b.x(),b.z()));
            Random rng=new Random(SilkLayout.mix(key+0x4d5e));
            double span=length-2*LEAD;
            double limit=Math.min(Math.PI,Math.min(span*0.00635,span*span*0.000022));
            boolean revolution=span>=352 && rng.nextDouble()<0.45;
            double roll=(revolution ? 2*Math.PI : Math.sqrt(rng.nextDouble(0.2,1))*limit)*(rng.nextBoolean()?1:-1);
            // The midpoint can drift both upwards and sideways, independently
            // of the selected normal. Bound acceleration on shorter spans.
            double c=(b.x()-a.x())/length,s=(b.z()-a.z())/length;
            double direction=rng.nextDouble(2*Math.PI);
            double reach=Math.min(32,span*Math.max(0,span-112)*0.00024);
            Vec3 bow=new Vec3(-s*Math.cos(direction),Math.sin(direction),c*Math.cos(direction));
            return new Turn(a.x(),a.z(),c,s,length,roll,bow.scale(reach));
        }

        double along(double px,double pz) { return (px-x)*c+(pz-z)*s; }
        double across(double px,double pz) { return (pz-z)*c-(px-x)*s; }
        boolean near(double px,double pz,double margin) {
            double t=along(px,pz);
            return t>=LEAD-margin && t<=length-LEAD+margin && Math.abs(across(px,pz))<=32+margin;
        }

        // Evaluate before rounding the first/last 56 blocks. Leave room
        // for the road width, its full thickness and neighbouring branches.
        boolean clear(List<SilkNetwork.Arc> roads) {
            for (var road:roads) {
                double[] xs=road.xs(),zs=road.zs();
                if (xs[0]==x && zs[0]==z && Math.abs(along(xs[xs.length-1],zs[zs.length-1])-length)<0.001
                        && Math.abs(across(xs[xs.length-1],zs[zs.length-1]))<0.001) continue;
                for (int i=0;i<xs.length;i++) {
                    double t=along(xs[i],zs[i]);
                    if (t>50 && t<length-50 && Math.abs(across(xs[i],zs[i]))<45) return false;
                }
            }
            return true;
        }

        private static double ease(double t) {
            return t*t*t*(10+t*(-15+t*6));
        }
        double fade(double w) {
            return w<=16 ? 1 : w>=32 ? 0 : ease((32-w)/16);
        }

        double weight(double px,double pz) {
            double t=along(px,pz),w=Math.abs(across(px,pz));
            if (t<=LEAD || t>=length-LEAD || w>=32) return 0;
            double u=(Math.min(t,length-t)-LEAD)/(0.5*length-LEAD);
            return ease(u)*fade(w);
        }

        double rate(double t) {
            double half=length*0.5-LEAD;
            double u=(Math.min(t,length-t)-LEAD)/half;
            return Math.copySign(30*u*u*(1-u)*(1-u)/half,length*0.5-t);
        }
    }

    private double height(SilkLayout layout,double x,double z) {
        double y=layout.base(x,z);
        for (var knot:knots) y+=knot.offset(x,z);
        return y;
    }

    Vec3 surface(SilkLayout layout,double x,double z) {
        return surface(layout,x,z,x,z);
    }

    // The fade spans empty storage cells. Hold it fixed when transporting
    // the depth axis, otherwise its derivative gives a fictitious cliff
    // that can reverse the proxy's motion in free flight.
    Vec3 surface(SilkLayout layout,double x,double z,double px,double pz) {
        double y=height(layout,x,z);
        Vec3 point=new Vec3(x,y,z);
        for (var turn:turns) {
            double d=turn.along(x,z);
            if (d<=Turn.LEAD || d>=turn.length-Turn.LEAD) continue;
            double fade=turn.fade(Math.abs(turn.across(px,pz)));
            double weight=Turn.ease((Math.min(d,turn.length-d)-Turn.LEAD)/(0.5*turn.length-Turn.LEAD))*fade;
            if (weight==0) continue;
            double angle=turn.angle*weight;
            if (Math.abs(turn.angle)==2*Math.PI) {
                // A winding must continue through the midpoint. Taper the
                // displacement (not its angle) outside the physical ribbon.
                double u=(turn.along(x,z)-Turn.LEAD)/(turn.length-2*Turn.LEAD);
                angle=turn.angle*Turn.ease(u);
            }
            double w=turn.across(x,z);
            double cx=x+turn.s*w,cz=z-turn.c*w;
            // Rotate the actual transverse vector about the lifted spine,
            // preserving the longitudinal component on a sloping section.
            double h=height(layout,cx,cz);
            double slope=(height(layout,cx+turn.c*0.25,cz+turn.s*0.25)
                    -height(layout,cx-turn.c*0.25,cz-turn.s*0.25))*2;
            Vec3 tangent=new Vec3(turn.c,slope,turn.s);
            Vec3 axis=tangent.normalize();
            Vec3 width=new Vec3(-turn.s*w,y-h,turn.c*w);
            double cos=Math.cos(angle);
            Vec3 rolled=width.scale(cos).add(axis.cross(width).scale(Math.sin(angle)))
                    .add(axis.scale(axis.dot(width)*(1-cos)));
            // Minimal rotation to the new tangent. This keeps every
            // cross section perpendicular even at maximum lateral drift.
            double t=turn.along(x,z);
            Vec3 next=tangent.add(turn.bow.scale(turn.rate(t)*fade)).normalize();
            Vec3 v=axis.cross(next);
            Vec3 spin=v.cross(rolled);
            Vec3 shift=rolled.subtract(width).add(spin).add(v.cross(spin).scale(1/(1+axis.dot(next))));
            if (Math.abs(turn.angle)==2*Math.PI) shift=shift.scale(fade);
            point=point.add(turn.bow.scale(weight)).add(shift);
        }
        return point;
    }
}
