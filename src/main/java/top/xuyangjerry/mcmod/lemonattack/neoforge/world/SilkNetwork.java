package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.Collections;

import static top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkLayout.*;

/** A finite neighbourhood of an infinite graph. No random stream or edge
 * decision depends on chunk order. Local priority comparisons in bounded passes keep
 * the dependency radius bounded even on a completely unexplored map. */
final class SilkNetwork {
    private static final int GRID=256, MAX_EDGE=800, SPACING=242;
    private final SilkLayout layout;
    private final List<Node> nodes=new ArrayList<>();
    private final ArrayList<Arc> arcs=new ArrayList<>();

    // x,z index the orthogonal save. The embedded point and its tangent
    // plane participate in spacing, neighbourhood tests and the surface.
    record Node(double x,double z,Pair site,int lane,int end, SilkRelief.Knot knot) {
        double distance2(Node other) {
            double dh=knot.height()-other.knot.height();
            return d2(other.x,other.z)+dh*dh;
        }

        double d2(double px,double pz) {
            double dx=x-px,dz=z-pz;
            return dx*dx+dz*dz;
        }
    }

    private void anchor(Pair p,double u,double v,int lane,int end) {
        var point=p.point(u,v);
        nodes.add(new Node(point.x,point.z,p,lane,end,layout.knot(point.x,point.z)));
    }

    private static boolean inside(Pair p,double x,double z,double margin) {
        return Math.abs(p.across(x,z))<198+margin && Math.abs(p.along(x,z))<BEND+margin;
    }

    private record Candidate(Node node,double priority,double spacing,int pass) {}

    // Cells only index a point cloud. No preferred centre or mandatory
    // sample per cell. A local winner can block the next round, never
    // another candidate outside the fixed dependency halo.
    @SuppressWarnings("unchecked")
    private void scatter(int i0,int i1,int j0,int j1) {
        int stride=j1-j0+3;
        List<Candidate>[] bins=(List<Candidate>[])new List<?>[(i1-i0+3)*stride];
        for (int i=i0-1;i<=i1+1;i++) for (int j=j0-1;j<=j1+1;j++) {
            int k=(i-i0+1)*stride+j-j0+1;
            bins[k]=new ArrayList<>();
            Random r=new Random(layout.seed(i,j)^0xd84e9cd2L);
            int draws=r.nextInt(3,11);
            for (int n=0;n<draws;n++) {
                double x=GRID*(i+r.nextDouble()),z=GRID*(j+r.nextDouble());
                if (inside(layout.at(x,z),x,z,32)) continue;
                var point=new Node(x,z,null,0,0,layout.knot(x,z));
                double density=Math.sin(x/436+layout.phase())*Math.cos(z/378-layout.phase());
                bins[k].add(new Candidate(point,r.nextDouble(),SPACING+13*density,r.nextInt(4)));
            }
        }
        for (int pass=0;pass<4;pass++) {
            for (int i=i0;i<=i1;i++) for (int j=j0;j<=j1;j++) {
                int k=(i-i0+1)*stride+j-j0+1;
                next: for (var p:bins[k]) {
                    if (p.pass!=pass) continue;
                    Node a=p.node;
                    for (int u=-1;u<=1;u++) for (int v=-1;v<=1;v++)
                        for (var q:bins[k+u*stride+v]) {
                            if (q.pass!=pass || q.priority<=p.priority) continue;
                            double gap=Math.max(q.spacing,p.spacing);
                            if (a.distance2(q.node)<gap*gap || a.d2(q.node.x,q.node.z)<208*208)
                                continue next;
                        }
                    for (Node n:nodes) {
                        if (a.d2(n.x,n.z)<208*208 || a.distance2(n)<p.spacing*p.spacing) continue next;
                    }
                    nodes.add(a);
                }
            }
        }
    }

    private void sample(int cx,int cz) {
        // Each pass can propagate a conflict at most one cell.
        int reach=MAX_EDGE+4*GRID+1280;
        for (int i=Math.floorDiv(cx-reach-640,CELL);i<=Math.floorDiv(cx+reach+640,CELL);i++)
            for (int j=Math.floorDiv(cz-reach-640,CELL);j<=Math.floorDiv(cz+reach+640,CELL);j++) {
                Pair site=layout.pair(i,j);
                for (int end:new int[]{-1,1}) {
                    for (int lane:new int[]{-1,1}) anchor(site,LANE*lane,END*end,lane,end);
                }
            }
        nodes.add(new Node(0,0,null,0,0,layout.knot(0,0)));
        int i0=Math.floorDiv(cx-reach,GRID), i1=Math.floorDiv(cx+reach,GRID);
        int j0=Math.floorDiv(cz-reach,GRID), j1=Math.floorDiv(cz+reach,GRID);
        scatter(i0,i1,j0,j1);
    }

    // A point hidden behind the reserved crossing cannot suppress a
    // visible edge. Otherwise an exit can lose its only continuation.
    private static boolean blocked(Pair p,Node a,Node b) {
        double u=p.across(a.x,a.z),v=p.along(a.x,a.z);
        double x=p.across(b.x,b.z),z=p.along(b.x,b.z);
        if (Math.min(u,x)>214 || Math.max(u,x)<-214
                || Math.min(v,z)>BEND+16 || Math.max(v,z)<-BEND-16) return false;
        // Separating axis perpendicular to the candidate segment.
        return Math.abs(u*z-v*x)<=214*Math.abs(z-v)+(BEND+16)*Math.abs(x-u);
    }

    private boolean visible(Node a,Node b) {
        Pair p=layout.at((a.x+b.x)*0.5,(a.z+b.z)*0.5);
        if (blocked(p,a,b)) return false;
        Pair first=layout.at(a.x,a.z),last=layout.at(b.x,b.z);
        return (first.equals(p) || !blocked(first,a,b)) && (last.equals(p) || !blocked(last,a,b));
    }

    // Keep one outward continuation on the same side of each exit. This
    // prevents the neighbouring exit from becoming its sole closer witness.
    private Node continuation(Node exit) {
        var site=exit.site;
        Node best=null;
        double score=MAX_EDGE*MAX_EDGE;
        for (Node n:nodes) {
            if (site.equals(n.site)) continue;
            double d=n.distance2(exit);
            if (d>score) continue;
            double across=site.across(n.x,n.z)*exit.lane;
            double along=site.along(n.x,n.z)*exit.end-END;
            if (across<0 || along< -24) continue;
            double cost=d+0.6*(across-LANE)*(across-LANE);
            if (cost<score && visible(exit,n)) {
                score=cost;
                best=n;
            }
        }
        return best;
    }

    // Relative-neighbour edges form the backbone. Keep a seeded subset
    // of additional Gabriel edges (empty diameter disk, hence Delaunay).
    private boolean connect(Node a,Node b,double d2,long key) {
        // Never stitch the four exits back into a loop. Continue them
        // independently into the surrounding random graph.
        if (a.site!=null && a.site.equals(b.site)) return false;
        boolean optional=(mix(key)&255)<18;
        for (Node n:nodes) {
            if (n==a || n==b) continue;
            double da=n.distance2(a);
            if (da>=d2) continue;
            double db=n.distance2(b);
            if (db<d2 && (!optional || da+db<=d2) && visible(a,n) && visible(n,b)) return false;
        }
        return true;
    }

    // Only ordinary, local streets participate. Keep the four fixed ports,
    // their continuations and spawn out of the cut set. A proposal must
    // win at both ends, so at most one street is lost per fork.
    // From an affected endpoint, finding a proposed rectangle needs
    // two hops plus a witness for a relative-neighbour test. Including
    // the cut itself, 400 + 4 * 390 fits the 2016-block sampling halo.
    private static final double BLOCK_SIDE=390;
    private record Roll(Arc arc,SilkRelief.Turn turn) {}
    private record Edge(Node a,Node b,Arc arc,long key) {
        Node other(Node n) { return n==a ? b : a; }
        double length2() { return a.d2(b.x,b.z); }
        boolean longer(Edge e) {
            return length2()>e.length2() || length2()==e.length2() && key>e.key;
        }
    }

    private static boolean ordinary(Node n) {
        return n.site==null && (n.x!=0 || n.z!=0);
    }

    private static boolean parallel(Node a,Node b,Node c,Node d) {
        double dot=(b.x-a.x)*(d.x-c.x)+(b.z-a.z)*(d.z-c.z);
        return dot>0.94*Math.sqrt(a.d2(b.x,b.z)*c.d2(d.x,d.z));
    }

    private static boolean rectangle(Node a,Node b,Node c,Node d) {
        // Both pairs within 20 degrees. Check the diagonals as well so
        // a slanted diamond or a long hairpin retains its loop.
        if (!parallel(a,b,d,c) || !parallel(a,d,b,c)) return false;
        double u=a.d2(c.x,c.z),v=b.d2(d.x,d.z);
        return Math.abs(u-v)<0.44*(u+v);
    }

    private static boolean bypass(Edge e,IdentityHashMap<Node,List<Edge>> links,boolean checkPriority) {
        for (Edge left:links.get(e.a)) {
            if (left==e) continue;
            Node d=left.other(e.a);
            for (Edge right:links.get(e.b)) {
                if (right==e) continue;
                Node c=right.other(e.b);
                if (d==c || !rectangle(e.a,e.b,c,d)) continue;
                for (Edge across:links.get(c)) {
                    // The other two sides touch our endpoints. Only the
                    // opposite edge could also win, so give it priority
                    // if longer and both its ends are forks.
                    if (across.other(c)==d && (!checkPriority || e.longer(across)
                            || !ordinary(c) || !ordinary(d) || links.get(c).size()<3 || links.get(d).size()<3)) return true;
                }
            }
        }
        return false;
    }

    private static Set<Arc> openBlocks(IdentityHashMap<Node,List<Edge>> links) {
        var choice=new IdentityHashMap<Node,Edge>();
        links.forEach((node,edges)->{
            if (edges.size()<3 || !ordinary(node)) return;
            Edge best=null;
            for (Edge e:edges) {
                if (!ordinary(e.other(node)) || links.get(e.other(node)).size()<3) continue;
                if ((best==null || e.longer(best)) && bypass(e,links,false)) best=e;
            }
            if (best!=null) choice.put(node,best);
        });
        var removed=Collections.newSetFromMap(new IdentityHashMap<Arc,Boolean>());
        choice.forEach((node,e)->{
            if (node==e.a && choice.get(e.b)==e && bypass(e,links,true)) removed.add(e.arc);
        });
        return removed;
    }

    SilkNetwork(SilkLayout layout,int cx,int cz) {
        this.layout=layout;
        sample(cx,cz);
        // Include neighbours of the far endpoint when checking clearance
        // for twists that begin in this region and end in another.
        double reach=MAX_EDGE+1216;
        nodes.removeIf(n->Math.abs(n.x-cx)>reach || Math.abs(n.z-cz)>reach);
        var exits=new IdentityHashMap<Node,Node>();
        for (Node n:nodes) if (n.site!=null) exits.put(n,continuation(n));
        var candidates=new ArrayList<Roll>();
        var links=new IdentityHashMap<Node,List<Edge>>();
        var incident=new IdentityHashMap<Node,List<Tip>>();
        for (int i=0;i<nodes.size();i++) {
            Node a=nodes.get(i);
            for (int j=i+1;j<nodes.size();j++) {
                Node b=nodes.get(j);
                double d2=a.distance2(b);
                boolean lane=a.site!=null && a.site.equals(b.site) && a.end!=b.end
                        && a.lane==(a.site.junction().kind()==SilkJunction.Kind.FLAT ? -b.lane : b.lane);
                if ((!lane && d2>MAX_EDGE*MAX_EDGE) || Math.abs((a.x+b.x)*0.5-cx)>1616
                        || Math.abs((a.z+b.z)*0.5-cz)>1616) continue;
                long key=layout.seeds.edge(a.x,a.z,b.x,b.z);
                if (!lane && exits.get(a)!=b && exits.get(b)!=a && !connect(a,b,d2,key)) continue;
                // Reserve a straight storage spine for the portions that roll.
                // Their vertical curvature is supplied by the 3D knots.
                boolean rolling=!lane && a.d2(b.x,b.z)>262*262 && (mix(~key)&255)<192;
                Arc arc=Arc.create(a,b,new Random(key),lane || rolling);
                if (lane && a.site.junction().kind()==SilkJunction.Kind.FLAT) {
                    for (int k=0;k<arc.xs.length;k++) {
                        double v=END*(2.0*k/(arc.xs.length-1)-1);
                        var q=a.site.point(-a.lane*a.site.junction().flatOffset(v),v);
                        arc.xs[k]=q.x;
                        arc.zs[k]=q.z;
                    }
                }
                if (!lane && !clear(arc)) {
                    arc=Arc.straight(a,b,new Random(key));
                    if (!clear(arc)) continue;
                }
                if (rolling) {
                    var turn=SilkRelief.Turn.create(a,b,key);
                    if (turn.near(cx,cz,363)) candidates.add(new Roll(arc,turn));
                }
                if (a.site==null && b.site==null && d2<=BLOCK_SIDE*BLOCK_SIDE) {
                    Edge edge=new Edge(a,b,arc,key);
                    links.computeIfAbsent(a,k->new ArrayList<>()).add(edge);
                    links.computeIfAbsent(b,k->new ArrayList<>()).add(edge);
                }
                arcs.add(arc);
                incident.computeIfAbsent(a,k->new ArrayList<>()).add(new Tip(arc,false));
                incident.computeIfAbsent(b,k->new ArrayList<>()).add(new Tip(arc,true));
            }
        }
        for (Node n:nodes) if (Math.abs(n.x-cx)<512 && Math.abs(n.z-cz)<512) knots.add(n.knot);
        var removed=openBlocks(links);
        // Test against the full original neighbourhood. Removing a far
        // edge must never enable a different twist across a region seam.
        for (var roll:candidates)
            if (!removed.contains(roll.arc) && roll.turn.clear(arcs)) turns.add(roll.turn);
        if (!removed.isEmpty()) {
            arcs.removeIf(removed::contains);
            for (var ends:incident.values()) ends.removeIf(t->removed.contains(t.arc));
        }
        // Replace a two-way platform with two halves of a single quadratic
        // Bezier. Only touch vertices close enough to have a complete star.
        for (Node n:nodes) {
            if (Math.abs(n.x-cx)>360 || Math.abs(n.z-cz)>360 || n.x==0 && n.z==0) continue;
            var entries=incident.get(n);
            // Two-way exits are tied to fixed ports. Round their two
            // rails inside the lead-in without moving the through road.
            if (entries==null || entries.size()<(n.site!=null ? 2 : 3)) continue;
            var fork=SilkFork.create(n,entries);
            if (fork!=null) forks.add(fork);
        }
        for (Node n:nodes) {
            if (n.site!=null || n.x==0 && n.z==0 || Math.abs(n.x-cx)>400 || Math.abs(n.z-cz)>400
                    || inside(layout.at(n.x,n.z),n.x,n.z,104)) continue;
            var ends=incident.get(n);
            if (ends==null || ends.size()!=2) continue;
            Tip a=ends.get(0),b=ends.get(1);
            int i=a.trim(n),j=b.trim(n);
            double ax=a.x(i),az=a.z(i),bx=b.x(j),bz=b.z(j);
            a.round(n,i,ax,az,bx,bz);
            b.round(n,j,bx,bz,ax,az);
        }
        nodes.clear();
        arcs.removeIf(a->{
            for (int k=0;k<a.xs.length;k++)
                if (Math.abs(a.xs[k]-cx)<350 && Math.abs(a.zs[k]-cz)<350) return false;
            return true;
        });
    }

    final List<SilkFork> forks=new ArrayList<>();
    final List<SilkRelief.Knot> knots=new ArrayList<>();
    final List<SilkRelief.Turn> turns=new ArrayList<>();

    SilkRelief patch(int x,int z) {
        var points=new ArrayList<SilkRelief.Knot>();
        var rolls=new ArrayList<SilkRelief.Turn>();
        for (var point:knots) if (point.near(x,z,96)) points.add(point);
        for (var turn:turns) if (turn.near(x,z,46)) rolls.add(turn);
        return new SilkRelief(points.toArray(SilkRelief.Knot[]::new),rolls.toArray(SilkRelief.Turn[]::new));
    }

    record Tip(Arc arc,boolean reversed) {
        int index(int i) { return reversed ? arc.xs.length-1-i : i; }
        double x(int i) { return arc.xs[index(i)]; }
        double z(int i) { return arc.zs[index(i)]; }
        int trim(Node node) {
            int i=1;
            while (i<arc.xs.length/2 && node.d2(x(i),z(i))<56*56) i++;
            return i;
        }
        void round(Node n,int count,double ax,double az,double bx,double bz) {
            for (int i=0;i<count;i++) {
                double t=0.5*(1-i/(double)count);
                arc.xs[index(i)]=(1-t)*(1-t)*ax+2*t*(1-t)*n.x+t*t*bx;
                arc.zs[index(i)]=(1-t)*(1-t)*az+2*t*(1-t)*n.z+t*t*bz;
            }
        }
    }

    private boolean clear(Arc arc) {
        for (int i=1;i<arc.xs.length-1;i++) {
            double x=arc.xs[i],z=arc.zs[i];
            if (inside(layout.at(x,z),x,z,16)) return false;
        }
        return true;
    }

    void collect(int x,int z,List<SilkFork> local,List<Arc> roads) {
        for (var fork:forks) if (Math.abs(fork.x-x)<80 && Math.abs(fork.z-z)<80) local.add(fork);
        for (Arc arc:arcs) {
            for (int n=0;n<arc.xs.length;n++) {
                if (Math.abs(arc.xs[n]-x)<72 && Math.abs(arc.zs[n]-z)<72) {
                    roads.add(arc);
                    break;
                }
            }
        }
    }

    record Arc(double[] xs,double[] zs,double radius,double phase,double rise,double bank) {
        static Arc straight(Node a,Node b,Random rng) {
            return create(a,b,rng,true);
        }

        static Arc create(Node a,Node b,Random rng,boolean straight) {
            double[] xs=new double[41],zs=new double[41];
            double dx=b.x-a.x,dz=b.z-a.z;
            double bow=straight ? 0 : rng.nextDouble(-0.115,0.115);
            double twist=straight ? 0 : rng.nextDouble(-0.055,0.055);
            for (int i=0;i<xs.length;i++) {
                double u=i/(xs.length-1.0);
                double drift=4*u*(1-u)*(bow+twist*(2*u-1));
                xs[i]=a.x+dx*u-dz*drift;
                zs[i]=a.z+dz*u+dx*drift;
            }
            return new Arc(xs,zs,rng.nextDouble(6,8.5),rng.nextDouble(2*Math.PI),
                    straight ? 0 : rng.nextDouble(-3.2,2.4),straight ? 0 : rng.nextDouble(-0.23,0.23));
        }

        double width(double u) {
            double taper=Math.sin(Math.PI*u);
            return radius+1.2*taper*taper*Math.sin(4*Math.PI*u+phase);
        }

        void sample(double x,double z,SilkPaths.Column column) {
            double best=1024,along=0,across=0;
            for (int i=1;i<xs.length;i++) {
                double dx=xs[i]-xs[i-1],dz=zs[i]-zs[i-1];
                double px=x-xs[i-1],pz=z-zs[i-1];
                double u=Math.clamp((px*dx+pz*dz)/(dx*dx+dz*dz),0,1);
                px-=u*dx;
                pz-=u*dz;
                double squared=px*px+pz*pz;
                if (squared<best) {
                    best=squared;
                    along=(i-1+u)/(xs.length-1);
                    across=(dx*pz-dz*px)/Math.sqrt(dx*dx+dz*dz);
                }
            }
            if (best>256) return;
            double wave=2*Math.PI*along;
            double taper=Math.sin(Math.PI*along);
            taper*=taper;
            double width=width(along);
            double crown=rise+1.5*Math.sin(wave+phase);
            double roll=bank*Math.sin(1.5*wave+phase);
            column.add(width-Math.sqrt(best),rise==0 && bank==0 ? 0 : taper*(crown+roll*across));
        }
    }
}
