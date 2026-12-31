package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import net.minecraft.world.phys.Vec3;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReferenceArray;

/** Seeded, immutable chart. A cell owns a pair of through roads, never a return loop.
 * The influence of a pair ends inside its cell, including at maximum jitter. */
final class SilkLayout {
    static final int CELL=1536, LANE=104, END=400, BEND=352;
    static final double GAP=8;
    final long salt;
    final SilkSeed seeds;
    private final double densityPhase;
    double phase() { return densityPhase; }
    private final Wave[] waves=new Wave[4];
    private final ThreadLocal<Pair[]> pairs=ThreadLocal.withInitial(()->new Pair[64]);

    private final SilkStrands overhead,underfoot;
    SilkStrands strand(int layer) {
        if (layer==1) return overhead;
        if (layer==2) return underfoot;
        throw new IllegalArgumentException("Unknown ribbon layer "+layer);
    }

    SilkLayout(long salt) {
        this.salt=salt;
        seeds=new SilkSeed(salt);
        Random r=new Random(salt);
        double angle=r.nextDouble(Math.PI*2);
        densityPhase=angle;
        for (int i=0;i<waves.length;i++) {
            double scale=new double[]{402,275,185,125}[i];
            double amplitude=new double[]{89,46,20,8}[i];
            angle+=r.nextDouble(1.25,1.89);
            waves[i]=new Wave(Math.cos(angle)/scale,Math.sin(angle)/scale,
                    r.nextBoolean()?Math.PI/2:-Math.PI/2,amplitude);
        }
        double direction=r.nextDouble(2*Math.PI);
        overhead=new SilkStrands(salt,1,direction);
        underfoot=new SilkStrands(salt,-1,direction+r.nextDouble(0.78,1.29));
    }

    private record Wave(double x,double z,double phase,double amplitude) {}

    private record Region(int x,int z,SilkNetwork graph) {}
    private record Tile(int x,int z,SilkRelief patch) {}
    private final AtomicReferenceArray<Region> regions=new AtomicReferenceArray<>(64);
    private final AtomicReferenceArray<Tile> tiles=new AtomicReferenceArray<>(1024);

    SilkNetwork network(int rx,int rz) {
        int slot=(rx&7)+8*(rz&7);
        Region hit=regions.get(slot);
        if (hit!=null && hit.x==rx && hit.z==rz) return hit.graph;
        synchronized (regions) {
            hit=regions.get(slot);
            if (hit==null || hit.x!=rx || hit.z!=rz) {
                hit=new Region(rx,rz,new SilkNetwork(this,rx*512+256,rz*512+256));
                regions.set(slot,hit);
            }
            return hit.graph;
        }
    }

    private SilkRelief patch(double x,double z) {
        int tx=(int)Math.floor(x/64),tz=(int)Math.floor(z/64);
        int slot=(tx&31)+32*(tz&31);
        Tile tile=tiles.get(slot);
        if (tile==null || tile.x!=tx || tile.z!=tz) {
            tile=new Tile(tx,tz,network(tx>>3,tz>>3).patch(tx*64+32,tz*64+32));
            tiles.set(slot,tile);
        }
        return tile.patch;
    }

    double base(double x,double z) {
        double y=704;
        for (Wave wave:waves) y+=wave.amplitude*Math.sin(wave.x*x+wave.z*z+wave.phase);
        return y;
    }

    SilkRelief.Knot knot(double x,double z) {
        Random random=new Random(seed((int)Math.floor(x),(int)Math.floor(z))^0x662af37L);
        Pair p=at(x,z);
        double clearance=Math.hypot(Math.max(0,Math.abs(p.across(x,z))-198),
                Math.max(0,Math.abs(p.along(x,z))-BEND));
        double radius=Math.min(168,clearance);
        if (x==0 && z==0) radius=0;
        double weight=radius/168;
        double lift=random.nextDouble(-11,11)*weight*weight;
        // Pick a tangent-plane gradient in a disk around the regional
        // direction. Short approaches allow proportionally less tilt.
        double heading=random.nextDouble(2*Math.PI);
        double tilt=Math.sqrt(random.nextDouble())*0.225*weight;
        double dx=tilt*Math.cos(heading),dz=tilt*Math.sin(heading);
        double gx=0,gz=0;
        for (Wave wave:waves) {
            double d=wave.amplitude*Math.cos(wave.x*x+wave.z*z+wave.phase);
            gx+=d*wave.x;
            gz+=d*wave.z;
        }
        Vec3 normal=new Vec3(-gx-dx,1,-gz-dz).normalize();
        return SilkRelief.Knot.fit(x,z,base(x,z),gx,gz,radius,lift,normal);
    }

    static long mix(long value) { return SilkSeed.mix(value); }

    long seed(int i,int j) { return seeds.at(i,j); }

    record Pair(int i,int j,double x,double z,double c,double s,double slope,double bank,SilkJunction junction) {
        double across(double px,double pz) { return (px-x)*c+(pz-z)*s; }
        double along(double px,double pz) { return (pz-z)*c-(px-x)*s; }
        Vec3 point(double u,double v) { return new Vec3(x+c*u-s*v,64,z+s*u+c*v); }
        Pair with(SilkJunction next) { return new Pair(i,j,x,z,c,s,slope,bank,next); }
        boolean lane(double px,double pz) {
            return Math.abs(Math.abs(across(px,pz))-LANE)<18 && Math.abs(along(px,pz))<=BEND;
        }
    }

    Pair pair(int i,int j) {
        Pair[] cache=pairs.get();
        int slot=(i&7)+8*(j&7);
        Pair p=cache[slot];
        if (p==null || p.i!=i || p.j!=j) {
            Random r=new Random(seed(i,j));
            double angle=r.nextDouble(2*Math.PI);
            p=new Pair(i,j,(i+0.5)*CELL+r.nextDouble(-188,188),(j+0.5)*CELL+r.nextDouble(-188,188),
                    Math.cos(angle),Math.sin(angle),r.nextDouble(0.205,0.302)*(r.nextBoolean()?1:-1),
                    r.nextDouble(-0.30,0.30),SilkJunction.plan(seeds,i,j));
            var kind=p.junction.kind();
            if ((kind==SilkJunction.Kind.BRIDGE || kind==SilkJunction.Kind.WEAVE) && !clearance(p)) {
                // Keep the four ports, try a less tilted overpass, then
                // reconnect at grade. No neighbouring cache state is read.
                var old=p.junction;
                p=p.with(new SilkJunction(SilkJunction.Kind.BRIDGE,LANE-31,0,0,0.32,
                        old.leftRoll(),old.rightRoll()));
                if (!clearance(p)) p=p.with(new SilkJunction(SilkJunction.Kind.FLAT,0,0,0,0,0,0));
            }
            cache[slot]=p;
        }
        return p;
    }

    private boolean clearance(Pair p) {
        // The two centres have opposite horizontal/lift offsets at equal
        // longitudinal coordinates. Also compare staggered positions in
        // case either approach is steep. Reserve width, depth and sample error.
        double safe=2*Math.hypot(11,SilkTerrain.THICKNESS)+9;
        Vec3[] first=new Vec3[73];
        for (int k=0;k<first.length;k++) first[k]=sheet(p,-LANE,8*k-288);
        for (int k=0;k<first.length;k++) {
            Vec3 q=sheet(p,LANE,8*k-288);
            for (int t=Math.max(0,k-4);t<=Math.min(first.length-1,k+4);t++) {
                Vec3 a=first[t];
                double x=q.x-a.x,y=q.y-a.y,z=q.z-a.z;
                if (x*x+y*y+z*z<safe*safe) return false;
            }
        }
        return true;
    }

    Pair at(double x,double z) {
        return pair((int)Math.floor(x/CELL),(int)Math.floor(z/CELL));
    }

    // Flatten the empty space between the two storage lanes back into the
    // background chart. Only the central 36 blocks of either lane carry roads.
    private static double smooth(double a) {
        a=Math.clamp(a,0,1);
        return a*a*(3-2*a);
    }

    private Vec3 sheet(Pair p,double u,double v) {
        double side=Math.copySign(1,u);
        double w=u-side*LANE;
        var j=p.junction;
        boolean pinch=j.kind()==SilkJunction.Kind.PINCH;
        double flat=pinch ? 12 : 0;
        double t=Math.clamp((Math.abs(v)-flat)/(BEND-flat),0,1);
        double f=1-t*t*t*(10+t*(-15+6*t));
        double weight=smooth((88-Math.abs(w))/70);
        double df=-Math.copySign(30*t*t*(1-t)*(1-t)/(BEND-flat),v);
        if (!pinch) {
            // Spread the peak lateral speed while keeping both end
            // derivatives zero. A cubic would kink the extruded bottom.
            double g=t*(1-t);
            f+=8*g*g*g*(2*t-1);
            df=-Math.copySign(g*g*(54-112*g)/BEND,v);
        }
        double center,lift,du,dy,angle;
        if (pinch) {
            double a=side*(LANE-(LANE-GAP/2)*f);
            double h=side*p.slope*v*f;
            double roll=p.bank*f;
            angle=side*Math.PI/2*f+roll;
            double cr=Math.cos(roll),sr=Math.sin(roll);
            center=a*cr-h*sr;
            lift=a*sr+h*cr;
            double da=-side*(LANE-GAP/2)*df, dh=side*p.slope*(f+v*df);
            du=da*cr-dh*sr-lift*p.bank*df;
            dy=da*sr+dh*cr+center*p.bank*df;
        } else {
            double across=j.skew()*v-j.inset(),rise=j.height()+j.slope()*v;
            center=side*(LANE+across*f);
            lift=side*rise*f;
            du=side*(j.skew()*f+across*df);
            dy=side*(j.slope()*f+rise*df);
            angle=(side<0 ? j.leftRoll() : j.rightRoll())*f;
        }
        // Transport width with the tangent, then extrude depth along
        // the mapped normal in project(). Both lanes use the same base.
        double len=Math.sqrt(1+du*du+dy*dy);
        double ca=Math.cos(angle),sa=Math.sin(angle);
        double along=-(ca*du+sa*dy)/len;
        double x=center+w*(ca+du*along/(1+len));
        double y=lift+w*(sa+dy*along/(1+len));
        double z=v+weight*w*along;
        Vec3 q=p.point(u+weight*(x-u),z);
        // Both lanes share a base elevation at the meeting point.
        Vec3 sample=p.point(u*(1-f*weight),z);
        double height=base(sample.x,sample.z)+y*weight;
        return new Vec3(q.x,height,q.z);
    }

    boolean rolledChunk(int x,int z) {
        for (var turn:patch(x,z).turns()) if (turn.near(x,z,12)) return true;
        return false;
    }

    private boolean rolledChunkAt(double x,double z) {
        for (var turn:patch(x,z).turns())
            if (turn.weight(x,z)!=0 && Math.abs(turn.across(x,z))>15.9) return true;
        return false;
    }

    boolean buffer(double x,double z) {
        Pair p=at(x,z);
        if (p.junction.kind()!=SilkJunction.Kind.FLAT && Math.abs(p.across(x,z))<198 && Math.abs(p.along(x,z))<BEND)
            return !p.lane(x,z);
        for (var turn:patch(x,z).turns())
            if (turn.weight(x,z)!=0 && Math.abs(turn.across(x,z))>15) return true;
        return false;
    }

    Vec3 surface(double x,double z) {
        Pair p=at(x,z);
        double u=p.across(x,z),v=p.along(x,z);
        if (p.junction.kind()!=SilkJunction.Kind.FLAT && Math.abs(Math.abs(u)-LANE)<88 && Math.abs(v)<BEND) return sheet(p,u,v);
        return patch(x,z).surface(this,x,z);
    }

    Vec3 surface(double x,double z,int layer) {
        return layer==0 ? surface(x,z) : strand(layer).surface(x,z);
    }

    private record Sample(double x,double z,int layer,Vec3 surface,Vec3 normal) {}
    private final ThreadLocal<Sample[]> columns=ThreadLocal.withInitial(()->new Sample[8192]);

    Vec3 mesh(double x,double y,double z) {
        return project(x,y,z,SilkTerrain.index(y));
    }

    Vec3 project(double x,double y,double z,int layer) {
        double depth=y-SilkTerrain.datum(layer);
        // Most mesh vertices and all physical column tests repeat at
        // integer or half-integer positions. Keep the cache local to the
        // worker and to this world, including during a seed change.
        int ix=(int)(2*x),iz=(int)(2*z);
        boolean lattice=ix==2*x && iz==2*z;
        int slot=((ix&127)+128*(iz&63)+layer*2731)&8191;
        Sample[] cache=lattice ? columns.get() : null;
        Sample hit=lattice ? cache[slot] : null;
        if (hit!=null && hit.x==x && hit.z==z && hit.layer==layer)
            return depth==0 ? hit.surface : hit.surface.add(hit.normal.scale(depth));
        Vec3 center=surface(x,z,layer);
        if (depth==0) return center;
        Vec3 dx,dz;
        if (layer==0 && rolledChunkAt(x,z)) {
            var patch=patch(x,z);
            dx=patch.surface(this,x+0.02,z,x,z).subtract(patch.surface(this,x-0.02,z,x,z));
            dz=patch.surface(this,x,z+0.02,x,z).subtract(patch.surface(this,x,z-0.02,x,z));
        } else {
            dx=surface(x+0.02,z,layer).subtract(surface(x-0.02,z,layer));
            dz=surface(x,z+0.02,layer).subtract(surface(x,z-0.02,layer));
        }
        Vec3 normal=dz.cross(dx).normalize();
        if (lattice) cache[slot]=new Sample(x,z,layer,center,normal);
        return center.add(normal.scale(depth));
    }
}
