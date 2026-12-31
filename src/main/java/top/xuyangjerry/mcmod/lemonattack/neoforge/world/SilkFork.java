package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import static top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkNetwork.*;

/** Boundary of a junction in the common tangent chart. Only the inside
 * of the clipping circle is replaced. The circle never supplies land. */
final class SilkFork {
    static final int RADIUS=42;
    final double x,z;
    final Point tip,axis;
    private final Point[] outline;

    record Point(double x,double z) {
        Point add(Point b,double scale) { return new Point(x+b.x*scale,z+b.z*scale); }
        Point scale(double s) { return new Point(x*s,z*s); }
        Point unit() { return scale(1/Math.hypot(x,z)); }
        Point left() { return new Point(-z,x); }
    }

    private record Port(Point center, Point out, double width) {
        double angle() { return Math.atan2(center.z,center.x); }
        Point edge(int side) { return center.add(out.left(),side*width); }

        static Port on(Node n,Tip road) {
            int k=1;
            while (n.d2(road.x(k),road.z(k))<RADIUS*RADIUS) k++;
            Point p=new Point(road.x(k-1)-n.x(),road.z(k-1)-n.z());
            Point d=new Point(road.x(k)-road.x(k-1),road.z(k)-road.z(k-1));
            double t=Math.clamp((RADIUS-Math.hypot(p.x,p.z))/Math.hypot(d.x,d.z),0,1);
            double u=(k-1+t)/(road.arc().xs().length-1);
            return new Port(p.add(d,t),d.unit(),road.arc().width(road.reversed()?1-u:u));
        }
    }

    static SilkFork create(Node n,List<Tip> ends) {
        var ports=new ArrayList<Port>();
        for (Tip road:ends) ports.add(Port.on(n,road));
        ports.sort(Comparator.comparingDouble(Port::angle));
        int split=-1;
        double smallest=2*Math.PI;
        for (int i=0;i<ports.size();i++) {
            double gap=ports.get((i+1)%ports.size()).angle()-ports.get(i).angle();
            if (gap<0) gap+=2*Math.PI;
            // Unresolved, overlapping entrances keep their actual road union.
            if (gap<0.54) return null;
            if (gap<smallest) { smallest=gap; split=i; }
        }
        SilkFork patch=new SilkFork(n,ports,ports.size()==3 ? split : -1);
        // Reject a tight turn if rounding could clip the exit centre.
        if (ports.size()==2) {
            for (int a=-2;a<=2;a+=2) for (int b=-2;b<=2;b+=2)
                if (!patch.contains(a,b)) return null;
        }
        return patch;
    }

    private SilkFork(Node n,List<Port> ports,int split) {
        x=n.x();
        z=n.z();
        var points=new ArrayList<Point>();
        Point apex=null,axis=null;
        for (int i=0;i<ports.size();i++) {
            Port a=ports.get(i),b=ports.get((i+1)%ports.size());
            Point p=a.edge(1),q=b.edge(-1);
            points.add(a.edge(-1).add(a.out,6));
            points.add(p.add(a.out,6));
            points.add(p);
            if (i==split) {
                // Split just inside the stem. Both lips leave the same
                // point, almost tangent, before fanning out independently.
                Port stem=ports.get((i+2)%3);
                axis=a.center.unit().add(b.center.unit(),1).unit()
                        .add(stem.center.unit(),-0.32).unit();
                apex=axis.scale(4).add(axis.left(),(a.width-b.width)*0.65);
                Point r=apex.add(axis,11);
                cubic(points,p,p.add(a.out,-14),r.add(axis.left(),-0.8),apex);
                cubic(points,apex,r.add(axis.left(),0.8),q.add(b.out,-14),q);
            } else {
                double gap=b.angle()-a.angle();
                if (gap<0) gap+=2*Math.PI;
                // Meet the two offset rails without growing a circular hub.
                double handle=Math.clamp((RADIUS-(a.width+b.width)*0.5/Math.tan(gap/2))*1.12,6,57);
                cubic(points,p,p.add(a.out,-handle),q.add(b.out,-handle),q);
            }
        }
        tip=apex;
        this.axis=axis;
        outline=points.toArray(Point[]::new);
    }

    private static void cubic(List<Point> dest,Point a,Point b,Point c,Point d) {
        for (int k=1;k<=16;k++) {
            double t=k/16.0,s=1-t;
            dest.add(a.scale(s*s*s).add(b,3*s*s*t).add(c,3*s*t*t).add(d,t*t*t));
        }
    }

    boolean contains(double dx,double dz) {
        boolean land=false;
        Point prev=outline[outline.length-1];
        for (Point p:outline) {
            if ((p.z>dz)!=(prev.z>dz) && dx<(prev.x-p.x)*(dz-p.z)/(prev.z-p.z)+p.x) land=!land;
            prev=p;
        }
        return land;
    }
}
