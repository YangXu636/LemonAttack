package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import java.util.Random;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.world.phys.Vec3;

/**
 * A family of spatial splines. The straight coordinate t is only the address
 * of a block in the save. Each interval gets its own 3D bending plane and
 * transports a material frame along it, independently of its roll.
 */
final class SilkStrands {
    private static final double TAU=2*Math.PI;
    private static final int SPACING=345, STEP=486;
    private static final double MAX_SHIFT=96;
    private final long salt;
    private final SilkSeed seeds;
    private final int side;
    final double c,s,origin;
    private final Vec3 tangent,across;
    private final AtomicReferenceArray<Station> stations=new AtomicReferenceArray<>(1024);
    private final AtomicReferenceArray<Span> spans=new AtomicReferenceArray<>(1024);

    SilkStrands(long salt,int side,double heading) {
        this.salt=SilkLayout.mix(salt+side*0x6a09e667f3bcc909L);
        this.side=side;
        seeds=new SilkSeed(this.salt);
        c=Math.cos(heading);
        s=Math.sin(heading);
        tangent=new Vec3(c,0,s);
        across=new Vec3(-s,0,c);
        origin=new Random(this.salt).nextDouble(-105,105);
    }

    private long seed(int lane,int index) {
        return seeds.at(lane,index);
    }

    double offset(int lane) {
        return origin+SPACING*(double)lane+((seed(lane,-17493)>>>11)*0x1.0p-53-0.5)*92;
    }

    private double phase(int lane) {
        return (seed(lane,16791)>>>11)*0x1.0p-53*STEP;
    }

    private int lane(double w) { return (int)Math.floor((w-origin)/SPACING+0.5); }
    double lateral(double x,double z) { return z*c-x*s; }
    double along(double x,double z) { return x*c+z*s; }
    // Ramps join two different strands. The longitudinal separation
    // keeps the fork oblique. No intersection is inferred from X/Z alone.
    record Ramp(double t,double w,double run,double gap,double shift,double height,
                        double slope,double stretch,double bend) {
        double drift(double d) {
            double u=d/gap;
            return t+run*u+bend*4*u*(1-u);
        }

        double distance(double along,double lateral) {
            double d=lateral-w;
            if (d<0 || d>gap) return Double.POSITIVE_INFINITY;
            double gradient=(run+4*bend*(1-2*d/gap))/gap;
            return Math.abs(along-drift(d))/Math.sqrt(1+gradient*gradient);
        }
    }

    record Knot(double t,double shift,double height,double roll) {}
    private record Station(int lane,int index,Knot knot,Ramp ramp) {}

    private Knot raw(int lane,int index) {
        Random r=new Random(seed(lane,index));
        double t=index*(double)STEP+phase(lane)+r.nextDouble(-35,35);
        double shift=r.nextDouble(-78,78);
        double h=704+side*(314+112*Math.sin(r.nextDouble(TAU)));
        double roll=r.nextInt(8)*TAU/8+(seed(lane,-837)>>>11)*0x1.0p-53*TAU;
        return new Knot(t,shift,h,roll);
    }

    private int nearest(int lane,double t) {
        return (int)Math.floor((t-phase(lane))/STEP+0.5);
    }

    private int partner(int lane,int j) {
        return (SilkLayout.mix(seed(lane,j)+7329)&1)==0 ? lane-1 : lane+1;
    }

    private Ramp link(int lane,int j,Knot point) {
        int other=partner(lane,j);
        int k=nearest(other,point.t);
        if (partner(other,k)!=lane) return null;
        Knot neighbor=raw(other,k);
        Knot a=lane<other ? point : neighbor,b=lane<other ? neighbor : point;
        double run=b.t-a.t;
        if (Math.abs(run)<48 || Math.abs(run)>158) return null;
        int left=Math.min(lane,other);
        double w=offset(left),gap=offset(left+1)-w;
        double dw=gap+b.shift-a.shift,dh=b.height-a.height;
        double stretch=Math.hypot(dw,dh)/gap;
        if (stretch<0.79 || stretch>1.20) return null;
        if (Math.abs(run)>0.39*gap) return null;
        double bend=run*0.10;
        return new Ramp(a.t,w,run,gap,a.shift,a.height,Math.atan2(-dh,dw),stretch,bend);
    }

    // Compare a whole approach and departure, not just the two bearings
    // at unrelated station indices. Read only the original chords so two
    // neighbours cannot recursively pull each other around.
    private double chord(int lane,double t) {
        int j=nearest(lane,t);
        Knot a=raw(lane,j);
        Knot b=raw(lane,t<a.t ? j-1 : j+1);
        return a.shift+(b.shift-a.shift)*(t-a.t)/(b.t-a.t);
    }

    private double sweep(int lane,int index,Knot p) {
        Knot a=raw(lane,index-1),b=raw(lane,index+1);
        double left=p.shift-a.shift,right=b.shift-p.shift;
        double similarity=0;
        for (int other:new int[]{lane-1,lane+1}) {
            double at=chord(other,p.t);
            double in=at-chord(other,a.t),out=chord(other,b.t)-at;
            similarity=Math.max(similarity,Math.max(0,1-Math.min(Math.abs(in-left),Math.abs(out-right))/88));
        }
        // A different wavelength and phase per strand. Broad bends vary
        // the spacing across several spans without moving ramp landings.
        long key=seed(lane,-4953);
        double wave=Math.sin(p.t/(236+((key>>>11)*0x1.0p-53)*174)+phase(lane)*TAU/STEP);
        double shift=p.shift+wave*(36+54*similarity);
        return Math.clamp(shift,-MAX_SHIFT,MAX_SHIFT);
    }

    private Station station(int lane,int index) {
        int slot=(lane&31)+32*(index&31);
        Station hit=stations.get(slot);
        if (hit!=null && hit.lane==lane && hit.index==index) return hit;
        Knot p=raw(lane,index);
        Ramp ramp=link(lane,index,p);
        if (ramp!=null) p=new Knot(p.t,p.shift,p.height,ramp.slope);
        else p=new Knot(p.t,sweep(lane,index,p),p.height,p.roll);
        hit=new Station(lane,index,p,ramp);
        stations.set(slot,hit);
        return hit;
    }

    Knot knot(int lane,int index) { return station(lane,index).knot; }

    Ramp branch(int lane,int index) { return station(lane,index).ramp; }

    private Ramp ramp(int i,double t,double w) {
        int left=w>=offset(i) ? i : i-1;
        Ramp r=station(left,nearest(left,t)).ramp;
        return r!=null && r.w==offset(left) && w>=r.w && w<=r.w+r.gap ? r : null;
    }

    double distance(double x,double z) {
        double t=along(x,z),w=lateral(x,z);
        int i=lane(w);
        double d=Math.abs(w-offset(i));
        Ramp r=ramp(i,t,w);
        return r==null ? d : Math.min(d,r.distance(t,w));
    }

    boolean occupied(double x,double z) {
        double t=along(x,z),w=lateral(x,z);
        int i=lane(w);
        double d=Math.abs(w-offset(i));
        double u=t+phase(i);
        double road=7.6+1.1*Math.sin(u/53)+0.75*Math.sin(u/29)-d;
        if (road>0) return true;
        Ramp r=ramp(i,t,w);
        if (r==null) return false;
        double branch=7-r.distance(t,w);
        double overlap=Math.max(0,8-Math.abs(road-branch));
        return Math.max(road,branch)+overlap*overlap/32>0;
    }

    Span span(int i,int j) {
        int slot=(i&31)+32*(j&31);
        Span span=spans.get(slot);
        if (span==null || span.lane!=i || span.index!=j) {
            span=new Span(i,j,knot(i,j),knot(i,j+1));
            spans.set(slot,span);
        }
        return span;
    }

    // Integral of the unit tangent, tabulated once per interval. Solve
    // for the pitch and speed that hit both endpoints. Unit endpoint
    // velocity and zero endpoint curvature make adjacent spans C2.
    private static final int N=96;
    private static final double[] BUMP=new double[N+1],ACCEL=new double[N+1];
    static {
        for (int i=0;i<=N;i++) {
            double u=Math.PI*i/N;
            BUMP[i]=Math.sin(u)*Math.sin(u);
            ACCEL[i]=1-Math.pow(Math.cos(u),64);
        }
    }

    // Choose the heading once at the shared knot, never separately at
    // each end of a span. Discourage the preceding lane's nearby bearing.
    private double heading(int lane,int index) {
        Station at=station(lane,index);
        if (at.ramp!=null) return 0;
        Knot k=at.knot;
        long key=seed(lane,index)^0x61cbeL;
        int j=nearest(lane-1,k.t);
        double neighbor=bearing(seed(lane-1,j)^0x61cbeL);
        double slope=bearing(key);
        if (Math.abs(slope-neighbor)<0.21) slope=-slope;
        // The integrated rise stays between the two knot offsets. The
        // sum of both Hermite drift weights is at most 5/16. Limit the
        // shared tangent against BOTH spans, leaving 24 blocks on either
        // side of the lane bisector and room in the tracking window.
        double w=offset(lane);
        double bound=Math.min(136,Math.min(w-offset(lane-1),offset(lane+1)-w)*0.5-24);
        double limit=Math.min(driftLimit(k,knot(lane,index-1),bound),
                              driftLimit(k,knot(lane,index+1),bound));
        return Math.copySign(Math.min(limit,Math.abs(slope)*(1-0.60*Math.abs(k.shift)/MAX_SHIFT)),slope);
    }

    private static double driftLimit(Knot a,Knot b,double bound) {
        double room=bound-Math.max(Math.abs(a.shift),Math.abs(b.shift));
        return room/(0.3125*Math.abs(a.t-b.t));
    }

    private static double bearing(long key) {
        double magnitude=0.32+0.20*((SilkSeed.mix(key)>>>11)*0x1.0p-53);
        return (key&1)==0 ? magnitude : -magnitude;
    }

    final class Span {
        final int lane,index;
        final Knot a,b;
        final double length,rotation,lead,tail;
        final Vec3 start,transverse;
        private final double[] forward=new double[N+1],rise=new double[N+1];
        private final double[] dx=new double[N+1],dy=new double[N+1];
        private final boolean steep;
        private final double pitch,enter,exit,extent,acceleration;

        Span(int lane,int index,Knot a,Knot b) {
            this.lane=lane;
            this.index=index;
            this.a=a;
            this.b=b;
            length=b.t-a.t;
            lead=station(lane,index).ramp==null ? 0 : 44;
            tail=station(lane,index+1).ramp==null ? 0 : 44;
            double w=offset(lane)+a.shift;
            start=new Vec3(c*a.t-s*w,a.height,s*a.t+c*w);
            Vec3 delta=across.scale(b.shift-a.shift).add(0,b.height-a.height,0);
            double distance=delta.length();
            transverse=distance<1e-6 ? across : delta.scale(1/distance);
            double ratio=distance/length;
            steep=length>=451 && ratio<=0.452 && Math.abs(b.height-a.height)>0.28*length;
            enter=heading(lane,index);
            exit=heading(lane,index+1);
            extent=steep || ratio>0.40 || lead+tail>0 ? 0.5 : 1;
            double lo=0,hi=Math.PI/2;
            for (int k=0;k<24;k++) {
                double mid=(lo+hi)*0.5;
                if (integrate(mid)<ratio) lo=mid;
                else hi=mid;
            }
            pitch=(lo+hi)*0.5;
            integrate(pitch);
            acceleration=Math.hypot(dx[N/2],dy[N/2])-1;
            forward[N]=length;
            rise[N]=distance;
            // Keep a signed, unwrapped angle. Identical endpoint normals
            // can deliberately encode one whole revolution.
            double turn=Math.IEEEremainder(b.roll-a.roll,TAU);
            long key=seed(lane,index)^salt;
            if (Math.abs(turn)<1e-8) turn=(key&1)==0 ? TAU : -TAU;
            else if ((SilkLayout.mix(key)&2)!=0) turn-=Math.copySign(TAU,turn);
            rotation=turn;
        }

        private double integrate(double angle) {
            double sum=0,gain=0;
            for (int k=0;k<=N;k++) {
                double u=BUMP[k];
                double theta=angle*(steep ? u*u*u : u);
                dx[k]=Math.cos(theta);
                dy[k]=Math.sin(theta);
                double w=(k==0 || k==N) ? 0.5 : 1;
                sum+=dx[k]*w;
                gain+=ACCEL[k]*dx[k]*w;
            }
            double boost=(N-sum)/gain;
            for (int k=0;k<=N;k++) {
                double speed=1+boost*ACCEL[k];
                dx[k]*=speed;
                dy[k]*=speed;
                if (k==0) continue;
                forward[k]=forward[k-1]+(dx[k]+dx[k-1])*length/(2*N);
                rise[k]=rise[k-1]+(dy[k]+dy[k-1])*length/(2*N);
            }
            return rise[N]/length;
        }

        private double interpolate(double[] f,double[] d,int k,double v) {
            return f[k]+(f[k+1]-f[k])*v*v*(3-2*v)
                    +length/N*v*(1-v)*((1-v)*d[k]-v*d[k+1]);
        }

        double roll(double u) {
            // Smooth acceleration at the ends, nearly constant spin in
            // the middle. The integral goes from exactly 0 to exactly 1.
            u=Math.clamp((u*length-lead)/(length-lead-tail),0,1);
            double r=Math.min(u,1-u),ramp=0.22;
            double amount=r<ramp ? r*r*r/(ramp*ramp)*(1-0.5*r/ramp) : r-ramp*0.5;
            amount/=1-ramp;
            return a.roll+rotation*(u<0.5 ? amount : 1-amount);
        }

        private static double drift(double t) {
            double q=1-t;
            return t*q*q*q*(1+3*t);
        }

        private static double rate(double t) {
            double q=1-t;
            return q*q*(1+2*t-15*t*t);
        }

        Vec3 surface(double t,double w) {
            double u=Math.clamp((t-a.t)/length,0,1);
            int k=Math.min(N-1,(int)(u*N));
            double v=u*N-k;
            Vec3 center=start.add(tangent.scale(interpolate(forward,dx,k,v)))
                    .add(transverse.scale(interpolate(rise,dy,k,v)));
            return crossSection(u,w,center,roll(u));
        }

        // Unrolled reference for measuring material twist independently
        // of the change of direction of the three-dimensional centreline.
        Vec3 reference(double u) {
            return crossSection(u,1,Vec3.ZERO,0).subtract(crossSection(u,0,Vec3.ZERO,0));
        }

        private Vec3 crossSection(double u,double w,Vec3 center,double r) {
            Vec3 width=across.scale(Math.cos(r)).add(0,-Math.sin(r),0);
            // Quintic Hermite offsets share first and second derivatives.
            // On steep spans let the offsets die out before the vertical.
            double l=Math.min(1,u/extent),h=Math.min(1,(1-u)/extent);
            center=center.add(across.scale(length*extent*(enter*drift(l)-exit*drift(h))));
            double slope=enter*rate(l)+exit*rate(h);
            double sine=Math.sin(Math.PI*u),q=sine*sine;
            double theta=pitch*(steep ? q*q*q : q);
            Vec3 axis=tangent.scale(Math.cos(theta)).add(transverse.scale(Math.sin(theta)));
            Vec3 rail=width.add(transverse.scale(width.dot(transverse)*(Math.cos(theta)-1)))
                    .add(tangent.scale(-width.dot(transverse)*Math.sin(theta)));
            double speed=1+acceleration*(1-Math.pow(Math.cos(Math.PI*u),64));
            Vec3 next=axis.scale(speed).add(across.scale(slope)).normalize();
            Vec3 rotation=axis.cross(next);
            Vec3 spin=rotation.cross(rail);
            rail=rail.add(spin).add(rotation.cross(spin).scale(1/(1+axis.dot(next))));
            return center.add(rail.scale(w));
        }
    }

    Vec3 storage(int lane,double t,double w,int layer) {
        double d=offset(lane)+w;
        return new Vec3(c*t-s*d,SilkTerrain.datum(layer),s*t+c*d);
    }

    Vec3 surface(double x,double z) {
        double t=along(x,z),w=lateral(x,z);
        int i=lane(w);
        double d=w-offset(i);
        // Extend the chart smoothly through empty space. A lane switch
        // happens only where both displacements have completely faded.
        double base=704+side*310;
        Vec3 flat=new Vec3(x,base,z);
        Ramp ramp=ramp(i,t,w);
        double distance=ramp==null ? Double.POSITIVE_INFINITY : ramp.distance(t,w);
        Vec3 result=flat;
        if (Math.abs(d)<118) {
            int j=(int)Math.floor((t-phase(i))/STEP);
            Span seg=span(i,j);
            if (t<seg.a.t) seg=span(i,j-1);
            else if (t>seg.b.t) seg=span(i,j+1);
            result=seg.surface(t,d);
            if (Math.abs(d)>32) result=result.lerp(flat,smooth((Math.abs(d)-32)/86)*smooth((distance-16)/24));
        }
        if (distance>=40 || Math.abs(d)<=11) return result;
        // The two matched knot planes already agree along the seam.
        // Ease the residual spacing correction away from both junctions.
        double v=w-ramp.w;
        double length=v+(ramp.stretch-1)*ramp.gap*smooth((v-36)/(ramp.gap-72));
        double lateral=ramp.w+ramp.shift+length*Math.cos(ramp.slope);
        Vec3 bridge=new Vec3(c*t-s*lateral,ramp.height-length*Math.sin(ramp.slope),s*t+c*lateral);
        double u=Math.clamp((Math.abs(d)-11)/30,0,1);
        double blend=u*u*u*(10+u*(-15+6*u))*smooth((40-distance)/25);
        return result.lerp(bridge,blend);
    }

    private static double smooth(double u) {
        u=Math.clamp(u,0,1);
        return u*u*(3-2*u);
    }
}
