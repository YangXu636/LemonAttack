package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.world.level.dimension.LevelStem;
import java.io.IOException;
import java.io.UncheckedIOException;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("lemonattack")
@PrefixGameTestTemplate(false)
public class SilkGameTests {
    @GameTest(template = "silk_test")
    public static void silkTerrain(GameTestHelper helper) {
        // GameTestServer uses a flat overworld. Exercise the actual data-pack generator directly.
        var access = helper.getLevel().registryAccess();
        var id = ResourceLocation.fromNamespaceAndPath("lemonattack", "silk");
        LevelStem stem;
        var file = id.withPath("dimension/silk.json");
        try (var reader = helper.getLevel().getServer().getResourceManager().openAsReader(file)) {
            stem = LevelStem.CODEC.parse(access.createSerializationContext(JsonOps.INSTANCE),
                    JsonParser.parseReader(reader)).getOrThrow();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        var generator = (NoiseBasedChunkGenerator)stem.generator();
        var settings = generator.generatorSettings();
        var biome = generator.getBiomeSource().possibleBiomes().iterator().next();
        var random = RandomState.create(settings.value(), access.registryOrThrow(Registries.NOISE).asLookup(), 1234);
        var height = LevelHeightAccessor.create(stem.type().value().minY(), stem.type().value().height());
        access.registryOrThrow(Registries.STRUCTURE).forEach(structure ->
                helper.assertTrue(!structure.biomes().contains(biome), "Unexpected structure"));
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                var column = generator.getBaseColumn(x, z, height, random);
                boolean land = !column.getBlock(63).isAir();
                if (x == 0 && z == 0) helper.assertTrue(land, "Missing landing point");
                if (x*x + z*z <= 64) helper.assertTrue(land, "Broken landing point");
                for (int y = 0; y < 256; y++) {
                    var state = column.getBlock(y);
                    int layer=SilkTerrain.index(y);
                    int datum=SilkTerrain.datum(layer);
                    boolean occupied=layer==0 ? land : !column.getBlock(datum-1).isAir();
                    boolean expected=occupied && y>=datum-SilkTerrain.THICKNESS && y<datum;
                    if (!(expected ? state.is(Blocks.CALCITE) : state.isAir())) {
                        helper.fail("Invalid column at " + x + ", " + y + ", " + z);
                        return;
                    }
                }
            }
        }
        var noises = access.registryOrThrow(Registries.NOISE).asLookup();
        var same = RandomState.create(settings.value(), noises, 1234).router().finalDensity();
        var other = RandomState.create(settings.value(), noises, 5678).router().finalDensity();
        int landCount = 0;
        int changed = 0, raised = 0, lowered = 0;
        for (int x = -768; x < 768; x += 12) {
            for (int z = -768; z < 768; z += 12) {
                var sample = new DensityFunction.SinglePointContext(x, 62, z);
                double value = random.router().finalDensity().compute(sample);
                helper.assertTrue(value == same.compute(sample), "Unstable seed");
                if (value > 0) {
                    landCount++;
                    var density = random.router().finalDensity();
                    int top = SilkLocate.generatedTop(density,x,z);
                    helper.assertTrue(top == SilkLocate.generatedTop(same,x,z),"Unstable elevation");
                    if (top>64) raised++;
                    if (top<64) lowered++;
                    for (int y=52;y<=68;y++) {
                        boolean solid = density.compute(new DensityFunction.SinglePointContext(x,y,z))>0;
                        helper.assertTrue(solid==(y>=top-SilkTerrain.THICKNESS && y<top),"Invalid road thickness");
                    }
                }
                if ((value > 0) != (other.compute(sample) > 0)) changed++;
            }
        }
        helper.assertTrue(raised>20 && lowered>20,"Roads did not rise and dip");
        helper.assertTrue(changed > 1000, "Seed did not alter paths");
        helper.assertTrue(landCount > 600 && landCount < 3200, "Unexpected path coverage");
        var fresh=RandomState.create(settings.value(),noises,1234).router().finalDensity();
        SilkSurface.withLayout(new SilkLayout(SilkSurface.salt(random)),()->{
            checkDeterminism(helper,same,fresh);
            checkWorld(helper,same);
        });
        helper.succeed();
    }

    private static void checkWorld(GameTestHelper helper,DensityFunction same) {
        Vec3 origin = new Vec3(0, 64, 0);
        for (double phase : new double[]{0, 0.7, 2.4, 5.1}) {
            Vec3 candidate = SilkLocate.find(origin,phase,(x,z) -> SilkLocate.generatedTop(same,x,z));
            helper.assertTrue(candidate != null, "No generated road pair");
            Vec3 otherSide = SilkTransit.destination(candidate,phase,(x,z) -> SilkLocate.generatedTop(same,x,z));
            helper.assertTrue(otherSide != null && SilkFolds.branches(candidate,phase).stream()
                    .anyMatch(v -> Math.abs(v.x-otherSide.x)<12), "Locator returned an unreachable sheet");
        }
        for (var kind:SilkJunction.Kind.values()) {
            Vec3 point=SilkLocate.find(origin,0,(x,z)->SilkLocate.generatedTop(same,x,z),kind);
            helper.assertTrue(point!=null && SilkSurface.layout().at(point.x,point.z).junction().kind()==kind,
                    "Missing landing for "+kind);
        }
        checkShape(helper,same);
        checkKnots(helper,same);
        checkSpacing(helper);
        checkSeams(helper);
        checkLayers(helper,same);
        for (long seed:new long[]{399,499,847,939}) {
            var layout=new SilkLayout(SilkLayout.mix(seed));
            var p=layout.pair(0,0);
            for (int sign:new int[]{-1,1}) for (int off:new int[]{-11,11})
                for (int v=-SilkLayout.BEND;v<=SilkLayout.BEND;v++) {
                    Vec3 q=p.point(sign*SilkLayout.LANE+off,v);
                    for (int y:new int[]{54,66}) {
                        Vec3 a=layout.mesh(q.x,y,q.z);
                        helper.assertTrue(a.distanceTo(layout.mesh(q.x+1,y,q.z))<=1.5
                                && a.distanceTo(layout.mesh(q.x,y,q.z+1))<=1.5,"Shear at "+q);
                    }
                }
        }
        checkGravity(helper);
        checkCrossing(helper);
        checkRemotePick(helper);
        checkRim(helper);
        checkFlight(helper);
    }

    private static SilkLayout.Pair jumpSite() {
        for (int x=0;x<2;x++) for (int z=0;z<2;z++) {
            var p=SilkSurface.layout().pair(x,z);
            if (p.junction().kind()==SilkJunction.Kind.PINCH) return p;
        }
        throw new AssertionError("Missing jump site");
    }

    private static void checkClearance(GameTestHelper helper,SilkLayout.Pair p) {
        // Bound the solid from both centrelines, including staggered longitudinal
        // offsets. A plan-view centre-line separation alone misses tilted edges.
        double min=Double.POSITIVE_INFINITY;
        int crossings=0,closestA=0,closestB=0;
        double prior=1,priorHeight=0;
        for (int t=-240;t<=240;t+=4) {
            Vec3 a=SilkSurface.world(p.point(SilkLayout.LANE,t),0);
            Vec3 b=SilkSurface.world(p.point(-SilkLayout.LANE,t),0);
            double lateral=p.across(a.x,a.z)-p.across(b.x,b.z);
            if (lateral*prior<0) {
                if (crossings>0 && p.junction().kind()==SilkJunction.Kind.WEAVE)
                    helper.assertTrue((a.y-b.y)*priorHeight<0,"Weave did not swap");
                priorHeight=a.y-b.y;
                crossings++;
            }
            prior=lateral;
            for (int u=t-44;u<=t+44;u+=4) {
                Vec3 q=SilkSurface.world(p.point(-SilkLayout.LANE,u),0);
                if (a.distanceTo(q)<min) {
                    min=a.distanceTo(q);
                    closestA=t;
                    closestB=u;
                }
            }
        }
        helper.assertTrue(min>2*Math.hypot(11,SilkTerrain.THICKNESS)+2,"Road clearance "+min+" "+p);
        if (p.junction().kind()==SilkJunction.Kind.WEAVE)
            helper.assertTrue(crossings==2,"Expected double crossing");
        // Load both five-block columns at once. An incorrect inverse or
        // spatial query must not let the rear road steal the foreground hit.
        Vec3 a=p.point(SilkLayout.LANE,closestA),b=p.point(-SilkLayout.LANE,closestB);
        for (var point:new Vec3[]{a,b}) {
            Vec3 far=point==a ? b : a;
            BlockPos block=BlockPos.containing(far).below();
            var level=helper.getLevel();
            for (int n=0;n<SilkTerrain.THICKNESS;n++)
                helper.assertTrue(level.isEmptyBlock(block.below(n)),"Occupied junction fixture");
            try {
                for (int n=0;n<SilkTerrain.THICKNESS;n++)
                    level.setBlock(block.below(n),Blocks.CALCITE.defaultBlockState(),2);
                checkRoadPhysics(helper,point);
            } finally {
                for (int n=0;n<SilkTerrain.THICKNESS;n++)
                    level.setBlock(block.below(n),Blocks.AIR.defaultBlockState(),2);
            }
        }
        for (int side:new int[]{-1,1}) {
            Vec3 start=p.point(side*SilkLayout.LANE,0);
            Vec3 world=SilkSurface.world(start,0);
            helper.assertTrue(SilkFolds.branches(start,0).isEmpty(),"Bridge offered a false jump");
            Vec3 mapped=SilkSurface.inverse(world,start.add(1,2,-1),0);
            helper.assertTrue(mapped.distanceTo(start)<0.001,"Bridge inverse error");
        }
    }

    private record SiteSample(int top,Vec3 point,SilkJunction junction) {}

    private static SiteSample sample(SilkLayout layout,DensityFunction density,int k) {
        int x=((k*457)%2367)-1177,z=((k*163)%2299)-1143;
        int layer=k%SilkTerrain.LAYERS;
        return new SiteSample(SilkLocate.generatedTop(density,x,z,layer),
                layout.mesh(x+0.5,SilkTerrain.datum(layer)-2,z+0.5),layout.at(x,z).junction());
    }

    private static void checkDeterminism(GameTestHelper helper,DensityFunction density,DensityFunction fresh) {
        SilkLayout first=SilkSurface.layout(),second=new SilkLayout(first.salt);
        SiteSample[] expected=new SiteSample[4096];
        for (int k=0;k<expected.length;k++) expected[k]=sample(first,density,k);
        var pool=java.util.concurrent.Executors.newFixedThreadPool(4);
        try {
            var tasks=new java.util.ArrayList<java.util.concurrent.CompletableFuture<Void>>();
            for (int n=0;n<4;n++) {
                int offset=n;
                tasks.add(java.util.concurrent.CompletableFuture.runAsync(()->{
                    for (int k=expected.length-1-offset;k>=0;k-=4) {
                        if (!sample(second,fresh,k).equals(expected[k]))
                            throw new AssertionError("Order-dependent terrain at "+k);
                    }
                },pool));
            }
            tasks.forEach(java.util.concurrent.CompletableFuture::join);
        } finally {
            pool.shutdownNow();
        }
        int forks=0;
        for (int i=-2;i<2;i++) for (int j=-2;j<2;j++) {
            for (var fork:first.network(i,j).forks) {
                if (fork.tip==null || Math.floor(fork.x/512)!=i || Math.floor(fork.z/512)!=j) continue;
                forks++;
                var lip=fork.tip.add(fork.axis,1);
                var root=fork.tip.add(fork.axis,-1);
                helper.assertTrue(!fork.contains(lip.x(),lip.z()) && fork.contains(root.x(),root.z()),
                        "Rounded split "+fork.x+","+fork.z);
            }
        }
        helper.assertTrue(forks>0,"Missing tapered forks");
        System.out.println("Silk reproducible samples="+expected.length+" forks="+forks);
    }

    private static void checkShape(GameTestHelper helper,DensityFunction density) {
        double tightest=Double.POSITIVE_INFINITY,peak=0;
        int gentle=0,samples=0;
        int[] kinds=new int[4];
        Vec3 eye=new Vec3(0,64,0);
        for (int i=-2;i<2;i++) for (int j=-2;j<2;j++) {
            var p=SilkSurface.layout().pair(i,j);
            var kind=p.junction().kind();
            kinds[kind.ordinal()]++;
            boolean flat=kind==SilkJunction.Kind.FLAT;
            boolean pinch=kind==SilkJunction.Kind.PINCH;
            if (!flat && !pinch) checkClearance(helper,p);
            for (int sign:new int[]{-1,1}) {
                for (int v=-SilkLayout.END;v<=SilkLayout.END;v+=4) {
                    Vec3 lane=p.point(sign*(flat ? p.junction().flatOffset(v) : SilkLayout.LANE),v);
                    int top=SilkLocate.generatedTop(density,(int)Math.floor(lane.x),(int)Math.floor(lane.z));
                    helper.assertTrue(top>=61,"Missing through road "+lane+" v="+v+" sign="+sign+" "+p+" salt="+SilkSurface.layout().salt);
                    if (!flat && Math.abs(v)<288) {
                        Vec3 empty=p.point(0,v);
                        helper.assertTrue(SilkLocate.generatedTop(density,(int)Math.floor(empty.x),
                                (int)Math.floor(empty.z))==SilkTerrain.EMPTY,"Return road inside pair");
                    }
                    Vec3 mapped=SilkSurface.world(lane,0);
                    Vec3 camera=SilkSurface.warp(eye,lane.subtract(eye),0);
                    helper.assertTrue(SilkSurface.frame(0,0,0).global(camera)
                            .distanceTo(mapped.subtract(SilkSurface.world(eye,0)))<1e-7,"Camera changed mesh");
                    Vec3 other=SilkSurface.world(p.point(-sign*SilkLayout.LANE,v),0);
                    if (pinch && v==0) {
                        helper.assertTrue(other.distanceTo(mapped)>=7 && other.distanceTo(mapped)<=9,"Pair gap");
                        helper.assertTrue(SilkTransit.destination(lane,0,(x,z)->SilkLocate.generatedTop(density,x,z))!=null,
                                "Pair not traversable "+lane);
                    }
                    if (pinch && Math.abs(v)>120) helper.assertTrue(other.distanceTo(mapped)>32,"Lanes did not separate");
                }
                if (flat) continue;
                for (int offset:new int[]{-9,0,9}) for (int y:new int[]{54,60,66}) {
                    for (int v=-SilkLayout.BEND;v<=SilkLayout.BEND;v++) {
                        Vec3 pos=p.point(sign*SilkLayout.LANE+offset,v).add(0,y-64,0);
                        Vec3 a=SilkSurface.world(pos,0);
                        Vec3 along=new Vec3(-p.s(),0,p.c());
                        Vec3 left=a.subtract(SilkSurface.world(pos.subtract(along),0));
                        Vec3 right=SilkSurface.world(pos.add(along),0).subtract(a);
                        double area2=left.cross(right).length();
                        double r=left.length()*right.length()*left.add(right).length()/(2*area2);
                        if (area2>1e-9) tightest=Math.min(tightest,r);
                        peak=Math.max(peak,right.length());
                        Vec3 x=SilkSurface.world(pos.add(1,0,0),0).subtract(a);
                        Vec3 z=SilkSurface.world(pos.add(0,0,1),0).subtract(a);
                        Vec3 vertical=SilkSurface.world(pos.add(0,1,0),0).subtract(a);
                        peak=Math.max(peak,Math.max(x.length(),z.length()));
                        helper.assertTrue(x.cross(vertical).dot(z)>0.3,"Inverted solid layer "+pos);
                        helper.assertTrue(a.y>=32 && Math.abs(vertical.length()-1)<1e-7,"Invalid road depth");
                    }
                }
            }
        }
        for (int x=-1408;x<=1408;x+=4) for (int z=-1408;z<=1408;z+=8) {
            if (SilkLocate.generatedTop(density,x,z)<61) continue;
            Vec3 a=SilkSurface.surface(x,z,0);
            Vec3 left=a.subtract(SilkSurface.surface(x-1,z,0));
            Vec3 right=SilkSurface.surface(x+1,z,0).subtract(a);
            if (2*left.cross(right).length()*400<left.length()*right.length()*left.add(right).length()) gentle++;
            samples++;
        }
        for (int n:kinds) helper.assertTrue(n>0,"Missing junction variant");
        System.out.println("Silk junctions "+java.util.Arrays.toString(kinds));
        System.out.println("Silk shape radius="+tightest+" peak="+peak+" gentle="+gentle+"/"+samples);
        helper.assertTrue(gentle>samples*0.60,"Too few gentle sections");
        helper.assertTrue(tightest>=64 && peak<=1.5,"Invalid bend radius="+tightest+" peak="+peak);
    }

    private static void checkKnots(GameTestHelper helper,DensityFunction density) {
        var layout=SilkSurface.layout();
        helper.assertTrue(SilkSurface.frame(0,0,0).up().y>0.99999,"Tilted spawn");
        double low=Double.MAX_VALUE,high=-Double.MAX_VALUE;
        int knots=0,turns=0,vertical=0,inverted=0;
        Vec3 upsideDown=null;
        for (int i=-3;i<3;i++) for (int j=-3;j<3;j++) {
            var graph=layout.network(i,j);
            for (var knot:graph.knots) {
                if (Math.floor(knot.x()/512)!=i || Math.floor(knot.z()/512)!=j) continue;
                var f=SilkSurface.frame(knot.x(),knot.z(),0);
                helper.assertTrue(Math.abs(f.center().y-knot.height())<1e-5
                        && f.up().dot(knot.normal())>0.99999,"Knot missed its target plane "+knot);
                low=Math.min(low,f.center().y);
                high=Math.max(high,f.center().y);
                knots++;
            }
            for (var turn:graph.turns) {
                double x=turn.x()+turn.c()*turn.length()/2,z=turn.z()+turn.s()*turn.length()/2;
                if (Math.floor(x/512)!=i || Math.floor(z/512)!=j) continue;
                int top=SilkLocate.generatedTop(density,(int)Math.floor(x),(int)Math.floor(z));
                helper.assertTrue(top>=61,"Rolled knot has no physical road");
                var frame=SilkSurface.frame(x,z,0);
                if (Math.abs(frame.up().y)<0.25) vertical++;
                if (frame.up().y<0) {
                    inverted++;
                    if (upsideDown==null) upsideDown=new Vec3(x,top,z);
                }
                turns++;
                Vec3 along=new Vec3(turn.c(),0,turn.s());
                for (int w:new int[]{-10,10}) for (int t=58;t<turn.length()-58;t+=3) {
                    Vec3 p=new Vec3(turn.x()-turn.s()*w,54,turn.z()+turn.c()*w).add(along.scale(t));
                    Vec3 mid=SilkSurface.world(p,0);
                    Vec3 left=mid.subtract(SilkSurface.world(p.subtract(along),0));
                    Vec3 right=SilkSurface.world(p.add(along),0).subtract(mid);
                    helper.assertTrue(right.length()<1.5 && 128*left.cross(right).length()
                            <=left.length()*right.length()*left.add(right).length(),"Excessive twist "+p);
                    Vec3 up=SilkSurface.world(p.add(0,1,0),0).subtract(mid);
                    helper.assertTrue(up.dot(SilkSurface.frame(p.x,p.z,0).up())>0.9999,"Twist normal mismatch");
                    Vec3 goal=mid.add(right);
                    helper.assertTrue(SilkSurface.world(SilkSurface.inverse(goal,p,0),0).distanceTo(goal)<0.001,
                            "Twist inverse failed");
                }
            }
        }
        System.out.println("Silk knots="+knots+" range="+low+".."+high+" turns="+turns
                +" vertical="+vertical+" inverted="+inverted);
        helper.assertTrue(high-low>250 && vertical>0 && upsideDown!=null,"Missing 3D road orientations");
        checkRoadPhysics(helper,upsideDown);
    }

    private static void checkLayers(GameTestHelper helper,DensityFunction density) {
        var layout=SilkSurface.layout();
        System.out.println("Silk test salt="+layout.salt);
        int windings=0,steep=0,overpasses=0,ramps=0;
        double peak=0,min=Double.POSITIVE_INFINITY;
        for (int layer=1;layer<SilkTerrain.LAYERS;layer++) {
            var track=layout.strand(layer);
            Vec3 landing=null;
            for (int i=-4;i<=4;i++) for (int j=-6;j<=6;j++) {
                var ramp=track.branch(i,j);
                if (ramp!=null && ramp.w()==track.offset(i)) {
                    ramps++;
                    for (double d=0;d<=ramp.gap();d+=1) {
                        Vec3 p=track.storage(i,ramp.drift(d),d,layer);
                        helper.assertTrue(SilkLocate.generatedTop(density,(int)Math.floor(p.x),
                                (int)Math.floor(p.z),layer)==p.y,"Gap in elevated fork "+p);
                        Vec3 e=new Vec3(-track.s,0,track.c);
                        Vec3 mid=SilkSurface.world(p,0);
                        Vec3 l=mid.subtract(SilkSurface.world(p.subtract(e),0));
                        Vec3 r=SilkSurface.world(p.add(e),0).subtract(mid);
                        peak=Math.max(peak,r.length());
                        min=Math.min(min,l.length()*r.length()*l.add(r).length()/(2*l.cross(r).length()));
                    }
                }
                var span=track.span(i,j);
                boolean full=Math.abs(span.rotation)>6.28;
                if (full) windings++;
                Vec3 prior=null;
                double winding=0,previousAngle=0;
                for (int n=0;n<=80;n++) {
                    double t=span.a.t()+span.length*n/80;
                    Vec3 p=track.storage(i,t,0,layer);
                    Vec3 up=SilkSurface.frame(p,0).up();
                    Vec3 a=SilkSurface.world(p,0);
                    Vec3 tangent=new Vec3(track.c,0,track.s);
                    Vec3 direction=SilkSurface.world(p.add(tangent),0).subtract(a).normalize();
                    if (n==40 && Math.abs(direction.y)>0.95) steep++;
                    Vec3 rail=span.reference(n/80.0);
                    double angle=Math.atan2(up.dot(rail),up.dot(rail.cross(direction)));
                    if (prior!=null) {
                        helper.assertTrue(prior.dot(up)>0.96,"Abrupt bank at "+p);
                        winding+=Math.IEEEremainder(angle-previousAngle,2*Math.PI);
                    }
                    previousAngle=angle;
                    prior=up;
                    if (n%10==0) {
                        int x=(int)Math.floor(p.x),z=(int)Math.floor(p.z);
                        helper.assertTrue(SilkLocate.generatedTop(density,x,z,layer)==p.y,"No road at "+p);
                        for (int d=-SilkTerrain.THICKNESS-1;d<=0;d++) {
                            boolean land=density.compute(new DensityFunction.SinglePointContext(x,(int)p.y+d,z))>0;
                            helper.assertTrue(land==(d>=-SilkTerrain.THICKNESS && d<0),"Incorrect layer depth");
                        }
                        if (SilkLocate.generatedTop(density,x,z)>0) overpasses++;
                        if (landing==null && full && n==40) landing=p;
                    }
                    for (int w:new int[]{-10,10}) {
                        Vec3 bottom=track.storage(i,t,w,layer).add(0,-SilkTerrain.THICKNESS,0);
                        Vec3 mid=SilkSurface.world(bottom,0);
                        Vec3 l=mid.subtract(SilkSurface.world(bottom.subtract(tangent),0));
                        Vec3 r=SilkSurface.world(bottom.add(tangent),0).subtract(mid);
                        peak=Math.max(peak,r.length());
                        min=Math.min(min,l.length()*r.length()*l.add(r).length()/(2*l.cross(r).length()));
                    }
                }
                helper.assertTrue(Math.abs(span.rotation)<=Math.PI*2 && Math.abs(winding-span.rotation)<0.03,"Lost winding "+winding);
            }
            helper.assertTrue(landing!=null,"No complete rotation");
            Vec3 center=SilkSurface.world(landing.add(0,1,0),0);
            Vec3 proxy=SilkPose.nearbyCenter(center);
            helper.assertTrue(proxy!=null && proxy.distanceTo(landing.add(0,1,0))<0.001,"Wrong layer inverse "+proxy);
            checkRoadPhysics(helper,landing);
        }
        System.out.println("Silk layers full="+windings+" steep="+steep+" stacked="+overpasses
                +" ramps="+ramps+" peak="+peak+" minRadius="+min);
        helper.assertTrue(ramps>0 && windings>0 && steep>0 && overpasses>0 && peak<=1.5 && min>=64,"Invalid 3D paths");
    }

    private static void checkRoadPhysics(GameTestHelper helper,Vec3 point) {
        var level=helper.getLevel();
        var viewer=helper.makeMockPlayer(GameType.CREATIVE);
        BlockPos floor=BlockPos.containing(point).below();
        for (int i=0;i<SilkTerrain.THICKNESS;i++) helper.assertTrue(level.isEmptyBlock(floor.below(i)),"Occupied twist fixture");
        try {
            for (int i=0;i<SilkTerrain.THICKNESS;i++) level.setBlock(floor.below(i),Blocks.CALCITE.defaultBlockState(),2);
            Vec3 feet=Vec3.atBottomCenterOf(floor.above());
            Vec3 up=SilkSurface.frame(feet,0).up();
            viewer.setPos(feet);
            Vec3 above=SilkSurface.world(feet.add(0,1.62,0),0);
            helper.assertTrue(SilkGravity.sample(level,above,0).normalize().dot(up)<-0.99,"Inverted gravity "+feet+" up="+up+" gravity="+SilkGravity.sample(level,above,0));
            var hit=SilkFolds.pick(viewer,feet.add(0,1.62,0),new Vec3(0,-1,0),5,3,0,1);
            helper.assertTrue(hit instanceof BlockHitResult b && b.getBlockPos().equals(floor)
                    && b.getDirection()==Direction.UP,"Inverted pick");
            Vec3 dive=up.scale(-18);
            var result=new SilkCollision(viewer,above,dive,0).glide(viewer,above,dive,up,0.6,0.3);
            helper.assertTrue(result.support()!=null && result.support().dot(up)>0.98
                    && floor.equals(result.block()),"Glide passed through inverted road");
        } finally {
            for (int i=0;i<SilkTerrain.THICKNESS;i++) level.setBlock(floor.below(i),Blocks.AIR.defaultBlockState(),2);
        }
    }

    private static void checkSpacing(GameTestHelper helper) {
        // This seeded quadrilateral straddles x=512. The long side between
        // two forks can open. The other three sides must still carry land.
        var test=new SilkLayout(7075694541182574609L);
        var graph=test.network(0,0);
        helper.assertTrue(column(graph,355,322)<0,"Closed rectangular shortcut");
        for (int[] p:new int[][]{{215,157},{375,60},{512,242}}) {
            boolean road=false;
            // Allow for the bow of the spline relative to its chord.
            for (int d=-44;d<=44;d+=4) {
                if (column(graph,p[0]+d,p[1])>0 || column(graph,p[0],p[1]+d)>0) road=true;
            }
            helper.assertTrue(road,"Missing detour near "+p[0]+","+p[1]);
        }

        int triples=0,windows=0;
        for (int seed=0;seed<8;seed++) {
            var layout=new SilkLayout(SilkLayout.mix(seed));
            for (int layer=1;layer<SilkTerrain.LAYERS;layer++) {
                var track=layout.strand(layer);
                for (int t=-2400;t<2400;t+=80) {
                    boolean previous=false;
                    for (int lane=-4;lane<4;lane++) {
                        double lo=Double.POSITIVE_INFINITY,hi=0;
                        for (int d=0;d<=320;d+=40) {
                            var a=track.storage(lane,t+d,0,layer);
                            var b=track.storage(lane+1,t+d,0,layer);
                            Vec3 delta=track.surface(b.x,b.z).subtract(track.surface(a.x,a.z));
                            double gap=track.lateral(delta.x,delta.z);
                            helper.assertTrue(gap>=48-1e-6,"Strands too close");
                            lo=Math.min(lo,gap);
                            hi=Math.max(hi,gap);
                        }
                        boolean parallel=hi-lo<40;
                        if (previous && parallel) triples++;
                        if (lane>-4) windows++;
                        previous=parallel;
                    }
                }
            }
        }
        System.out.println("Silk parallel triples="+triples+"/"+windows);
        helper.assertTrue(triples<0.07*windows,"Repeated long parallel runs");
    }

    private static void checkSeams(GameTestHelper helper) {
        // Generate each side independently, with different cache origins.
        // Both neighbourhoods must predict the same columns on the seam.
        var layout=SilkSurface.layout();
        for (int i=-1;i<=1;i++) for (int j=-1;j<=1;j++) {
            int x=i*512,z=j*512;
            var center=new SilkNetwork(layout,x+256,z+256);
            var left=new SilkNetwork(layout,x-256,z+256);
            var above=new SilkNetwork(layout,x+256,z-256);
            for (int t=0;t<512;t+=4) {
                // Query each independently built patch, including the part
                // of a roll where the spine lives on the other side.
                Vec3 a=center.patch(x,z+t).surface(layout,x,z+t);
                Vec3 b=center.patch(x+t,z).surface(layout,x+t,z);
                helper.assertTrue(a.distanceTo(left.patch(x,z+t).surface(layout,x,z+t))<1e-7
                        && b.distanceTo(above.patch(x+t,z).surface(layout,x+t,z))<1e-7,"Mapped seam split");
            }
            for (int t=0;t<512;t++) for (int k=-1;k<=1;k++) {
                helper.assertTrue(column(center,x+k,z+t)==column(left,x+k,z+t)
                        && column(center,x+t,z+k)==column(above,x+t,z+k),"Disconnected region seam");
            }
        }
    }

    private static int column(SilkNetwork network,int x,int z) {
        var nodes=new java.util.ArrayList<SilkFork>();
        var roads=new java.util.ArrayList<SilkNetwork.Arc>();
        network.collect(x,z,nodes,roads);
        return SilkPaths.roadTop(x,z,nodes,roads);
    }

    private static void checkGravity(GameTestHelper helper) {
        helper.assertTrue(SilkTerrain.HEIGHTMAP.sendToClient(),"Gravity requires a synchronized height map");
        Vec3 a = new Vec3(1,0,0).scale(SilkGravity.strength(0));
        Vec3 b = a.scale(-1);
        Vec3 c = new Vec3(0,-1,0).scale(SilkGravity.strength(0));
        helper.assertTrue(SilkGravity.limit(a.add(b)).length()<1e-10,"Opposing sheets did not cancel");
        Vec3 sum = SilkGravity.limit(a.add(c));
        helper.assertTrue(sum.x>0 && Math.abs(sum.x+sum.y)<1e-10,"Gravity ignored a direction");
        helper.assertTrue(Math.abs(SilkGravity.strength(SilkTerrain.HALF)-0.25)<1e-10,"Not inverse square");
        helper.assertTrue(SilkGravity.strength(48)==0,"Field cutoff");
        var q=new org.joml.Quaternionf();
        q=SilkFlight.align(q,new Vec3(0.00005,1,0),0.1);
        for (int i=0;i<140;i++) {
            Vec3 before=SilkTransit.basis(Vec3.ZERO,q).up();
            q=SilkFlight.align(q,new Vec3(0,-1,0),0.1);
            Vec3 after=SilkTransit.basis(Vec3.ZERO,q).up();
            helper.assertTrue(before.dot(after)>0.994,"Discontinuous gravity orientation");
        }
        helper.assertTrue(SilkTransit.basis(Vec3.ZERO,q).up().y<-0.999,"Could not turn upside down");
        Vec3 sideTarget=new Vec3(1,0,0);
        double lastTurn=1;
        for (double distance : new double[]{0,0.5,1.5,4,12}) {
            var turn=SilkFlight.follow(new org.joml.Quaternionf(),sideTarget,distance);
            double moved=SilkTransit.basis(Vec3.ZERO,turn).up().x;
            helper.assertTrue(moved>0 && moved<lastTurn,"Camera response did not slow with altitude");
            lastTurn=moved;
        }
        Vec3 forward = new Vec3(0,0,1);
        Vec3 drift = SilkFlight.glide(forward,forward,Vec3.ZERO);
        helper.assertTrue(drift.z>0.99 && drift.y==0,"Weightless glide lost momentum");
        Vec3 side = SilkFlight.glide(forward,forward,new Vec3(0.08,0,0));
        helper.assertTrue(side.x>0 && Math.abs(side.y)<1e-8,"Glide has a fixed down axis");
    }

    private static void checkRim(GameTestHelper helper) {
        // A diagonal rim has alternating X and Z collision faces. Walking
        // past a stair or jumping away from it must not switch the up axis.
        var level=helper.getLevel();
        var blocks=new java.util.ArrayList<BlockPos>();
        for (int x=-8;x<=8;x++) for (int z=-8;z<=8;z++) {
            if (x+z<0) continue;
            for (int y=64-SilkTerrain.THICKNESS;y<64;y++) {
                BlockPos pos=new BlockPos(x,y,z);
                helper.assertTrue(level.isEmptyBlock(pos),"Rim fixture requires empty space at "+pos);
                blocks.add(pos);
            }
        }
        try {
            for (BlockPos pos : blocks) level.setBlock(pos,Blocks.CALCITE.defaultBlockState(),2);
            Vec3 before=null;
            for (int i=-8;i<=8;i++) {
                Vec3 point=new Vec3(0.5+i*0.25,64-SilkTerrain.HALF,0.5-i*0.25);
                Vec3 center=SilkSurface.world(point,0);
                Vec3 tangent=SilkSurface.world(point.add(0.1,0,-0.1),0).subtract(center);
                Vec3 across=SilkSurface.world(point.add(0,0.1,0),0).subtract(center);
                Vec3 outward=across.cross(tangent).normalize();
                Vec3 near=SilkGravity.sample(level,center.add(outward.scale(1.3)),0).normalize();
                Vec3 apex=SilkGravity.sample(level,center.add(outward.scale(3.1)),0).normalize();
                helper.assertTrue(near.dot(outward)<-0.97,"Tilted rim normal "+i+" "+near.dot(outward));
                helper.assertTrue(near.dot(apex)>0.996,"Rim jump rolled "+i+" "+near.dot(apex));
                if (before!=null) helper.assertTrue(before.dot(near)>0.996,"Rim stair changed up axis "+i);
                before=near;
            }
        } finally {
            for (BlockPos pos : blocks) level.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
        }
    }

    private static void checkRemotePick(GameTestHelper helper) {
        var level=helper.getLevel();
        var viewer=helper.makeMockPlayer(GameType.CREATIVE);
        var p=jumpSite();
        Vec3 lane=p.point(SilkLayout.LANE,0);
        BlockPos pos=BlockPos.containing(lane).below(2);
        Vec3 target=Vec3.atBottomCenterOf(pos.above()).add(0,2,0);
        Vec3 start=SilkSurface.world(target,0);
        Vec3 eye=SilkSurface.inverse(start,p.point(-SilkLayout.LANE,0),0);
        helper.assertTrue(eye.distanceTo(target)>200 && SilkSurface.world(eye,0).distanceTo(start)<1e-5,
                "Missing remote eye");
        viewer.setPos(eye.add(0,-1.62,0));
        Vec3 rebased=SilkPose.nearbyCenter(start);
        helper.assertTrue(rebased!=null && rebased.distanceTo(target)<0.01
                && SilkSurface.world(rebased,0).distanceTo(start)<0.001,"Incorrect chart recovery "+rebased+" target="+target);
        helper.assertTrue(level.isEmptyBlock(pos) && level.isEmptyBlock(pos.below()),"Remote test site occupied");
        try {
            level.setBlock(pos.below(),Blocks.CALCITE.defaultBlockState(),2);
            level.setBlock(pos,Blocks.CALCITE.defaultBlockState(),2);
            var look=SilkSurface.frame(eye.x,eye.z,0).local(
                    SilkSurface.world(Vec3.atCenterOf(pos),0).subtract(start)).normalize();
            var hit=SilkFolds.pick(viewer,eye,look,5,3,0,1);
            helper.assertTrue(hit instanceof BlockHitResult block && block.getBlockPos().equals(pos)
                    && block.getDirection()==Direction.UP && Math.abs(hit.getLocation().y-63)<1e-6,
                    "Remote ray missed foreground or returned a mapped packet coordinate");
            helper.assertTrue(SilkFolds.pick(viewer,eye,look,0.5,0,0,1).getType()
                    ==net.minecraft.world.phys.HitResult.Type.MISS,"Picked beyond mapped reach");
            level.setBlock(pos,Blocks.TORCH.defaultBlockState(),2);
            var torch=SilkFolds.pick(viewer,eye,look,5,3,0,1);
            helper.assertTrue(torch instanceof BlockHitResult b && b.getBlockPos().equals(pos),
                    "Non-colliding outline was skipped");
        } finally {
            level.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
            level.setBlock(pos.below(),Blocks.AIR.defaultBlockState(),2);
        }
    }

    private static void checkCrossing(GameTestHelper helper) {
        var pair=jumpSite();
        Vec3 a=Vec3.atBottomCenterOf(BlockPos.containing(pair.point(-SilkLayout.LANE,0)));
        Vec3 b=SilkTransit.destination(a,0,(x,z)->64);
        helper.assertTrue(b!=null && b.distanceTo(a)>200,"Missing opposite road");
        for (Vec3 base:new Vec3[]{a,b}) for (int distance:new int[]{6,14,32}) {
            var cp=new net.minecraft.world.level.ChunkPos(BlockPos.containing(base));
            var remote=new net.minecraft.world.level.ChunkPos(BlockPos.containing(base==a ? b : a));
            Vec3 mapped=SilkSurface.world(base,0);
            var tracking=new SilkTracking(cp,distance,mapped);
            helper.assertTrue(tracking.contains(remote.x,remote.z) && tracking.contains(cp.x,cp.z),
                    "Lost opposite road or local chunks");
            // A high, lagging proxy must prioritize the actual eye on both axes.
            var far=new net.minecraft.world.level.ChunkPos(cp.x-80,cp.z+73);
            var view=new SilkTracking(far,distance,mapped);
            helper.assertTrue(view.priority(cp.toLong(),distance)<=2 && view.priority(far.toLong(),distance)==distance,
                    "Nearby visible chunks lost priority");
            for (int x=cp.x-56;x<=cp.x+56;x++) for (int z=cp.z-56;z<=cp.z+56;z++) {
                if (SilkSurface.surface(x*16+8,z*16+8,0).distanceTo(mapped)>distance*16) continue;
                helper.assertTrue(view.isInViewDistance(x,z) && view.contains(x+1,z)
                        && view.contains(x-1,z) && view.contains(x,z+1) && view.contains(x,z-1),
                        "Incomplete mapped view at "+x+","+z);
            }
        }
        // A deep glide under a high strip can keep the same proxy Y
        // while the real eye travels another two hundred blocks.
        Vec3 proxy=new Vec3(-26,9,27);
        Vec3 projected=SilkSurface.world(proxy,0);
        var diving=new SilkTracking(new net.minecraft.world.level.ChunkPos(-2,1),14,projected,
                SilkTracking.descent(proxy,projected,0));
        for (int offset : new int[]{0,-125,-210}) {
            var eye=SilkSurface.world(proxy.add(0,offset,0),0);
            for (int x=-54;x<=50;x++) for (int z=-13;z<=15;z++) {
                if (SilkSurface.surface(16*x+8,16*z+8,0).distanceTo(eye)<=224)
                    helper.assertTrue(diving.isInViewDistance(x,z),"Missing deep glide chunk "+x+","+z);
            }
        }
        var level = helper.getLevel();
        var viewer = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos floor = BlockPos.containing(b).below();
        BlockPos home = BlockPos.containing(a).below();
        // Never replace blocks in a player's world when /test is invoked manually.
        for (BlockPos pos : new BlockPos[]{floor,home,floor.above(),floor.above(2)}) {
            helper.assertTrue(level.isEmptyBlock(pos),"Test fixture requires empty space at " + pos);
        }
        for (int n=1;n<SilkTerrain.THICKNESS;n++)
            helper.assertTrue(level.isEmptyBlock(home.below(n)),"Gravity fixture must be empty");
        viewer.setPos(a);
        try {
            // Use an isolated, curved column. The caps retain the mass layer,
            // while both ends of each side must pull straight into the wall.
            for (int n=0;n<SilkTerrain.THICKNESS;n++) level.setBlock(home.below(n),Blocks.CALCITE.defaultBlockState(),2);
            Vec3 middle=SilkSurface.world(Vec3.atCenterOf(home.below(SilkTerrain.CORE_DEPTH-1)),0);
            for (int sign : new int[]{-1,1}) {
                Vec3 cap=SilkSurface.world(Vec3.atCenterOf(home.below(SilkTerrain.CORE_DEPTH-1)).add(0,sign*(SilkTerrain.HALF+1),0),0);
                Vec3 g=SilkGravity.sample(level,cap,0);
                Vec3 expected=SilkSurface.frame(a.x,a.z,0).up().scale(-sign);
                helper.assertTrue(g.normalize().dot(expected)>0.98,"Wrong cap gravity "+g+" expected "+expected);
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                for (int depth : new int[]{1,SilkTerrain.CORE_DEPTH-1,SilkTerrain.THICKNESS-2}) {
                    BlockPos block=home.below(depth);
                    Vec3 corner=Vec3.atLowerCornerOf(block).add(Math.max(0,side.getStepX()),0,Math.max(0,side.getStepZ()));
                    Vec3 a0=SilkSurface.world(corner,0);
                    Vec3 b0=SilkSurface.world(corner.add(0,1,0),0);
                    Vec3 c0=SilkSurface.world(corner.add(Math.abs(side.getStepZ()),1,Math.abs(side.getStepX())),0);
                    Vec3 wall=a0.add(b0).add(c0).scale(1.0/3);
                    Vec3 normal=b0.subtract(a0).cross(c0.subtract(a0)).normalize();
                    if (normal.dot(wall.subtract(middle))<0) normal=normal.scale(-1);
                    Vec3 outside=wall.add(normal.scale(0.9));
                    Vec3 g=SilkGravity.sample(level,outside,0);
                    Vec3 impact=normal.scale(-3);
                    Vec3 launchUp=SilkSurface.frame(a.x,a.z,0).up();
                    var sideLanding=new SilkCollision(viewer,outside,impact,0)
                            .glide(viewer,outside,impact,launchUp,0.6,0.3);
                    helper.assertTrue(sideLanding.support()!=null && sideLanding.support().dot(normal)>0.98,
                            "Glide did not land on "+side+" at depth "+depth);
                    helper.assertTrue(g.normalize().dot(normal)<-0.98,"Side gravity tilted at "+side+" depth "+depth+" g="+g+" n="+normal);
                }
            }
            Vec3 front=SilkSurface.frame(a.x,a.z,0).up();
            Vec3 below=SilkSurface.world(Vec3.atBottomCenterOf(home.below(SilkTerrain.THICKNESS-1)),0).subtract(front.scale(4));
            Vec3 rise=front.scale(18);
            var inverted=new SilkCollision(viewer,below,rise,0).glide(viewer,below,rise,front,0.6,0.3);
            helper.assertTrue(inverted.support()!=null && inverted.support().dot(front)<-0.98
                    && home.below(SilkTerrain.THICKNESS-1).equals(inverted.block()),"Glide did not land on the underside");
            Vec3 standing=Vec3.atBottomCenterOf(home.below(SilkTerrain.THICKNESS-1)).add(0,-viewer.getBbHeight()-0.002,0);
            viewer.setPos(standing);
            helper.assertTrue(SilkFolds.supportedUnderneath(viewer),"Stationary underside lost contact");
            viewer.setPos(standing.add(0,-0.1,0));
            helper.assertTrue(!SilkFolds.supportedUnderneath(viewer),"Underside caught an airborne player");
            viewer.setPos(standing);
            for (int n=0;n<SilkTerrain.THICKNESS;n++) level.setBlock(home.below(n),Blocks.AIR.defaultBlockState(),2);
            helper.assertTrue(!SilkFolds.supportedUnderneath(viewer),"Removed underside still supported player");
            level.setBlock(floor,Blocks.CALCITE.defaultBlockState(),2);
            Vec3 feet = a;
            Vec3 center = b;
            viewer.setPos(feet);
            Vec3 body = SilkSurface.world(feet.add(0,0.9,0),0);
            Vec3 far = SilkGravity.sample(level,body,0);
            helper.assertTrue(far.dot(SilkSurface.world(center,0).subtract(body))>0,"Opposite sheet ignored");
            level.setBlock(home,Blocks.CALCITE.defaultBlockState(),2);
            Vec3 both = SilkGravity.sample(level,body,0);
            helper.assertTrue(both.subtract(far).length()>0.01,"Local surface ignored");
            Vec3 jump = new Vec3(0,0.42,0);
            // A single glide tick crosses the whole gap and the far block.
            Vec3 shot=SilkSurface.world(center,0).subtract(body).normalize().scale(20);
            var collider=new SilkCollision(viewer,body,shot,0);
            var hitFar=collider.sweep(body,shot,SilkSurface.frame(feet.x,feet.z,0).up(),0.6,0.3);
            helper.assertTrue(hitFar!=null && hitFar.block().equals(floor) && hitFar.fraction()<0.7,
                    "Fast glide missed the folded sheet");
            Vec3 down=SilkSurface.world(feet.add(0,-4,0),0).subtract(body).normalize().scale(18);
            var hitNear=new SilkCollision(viewer,body,down,0).sweep(body,down,down.normalize().scale(-1),0.6,0.3);
            helper.assertTrue(hitNear!=null && hitNear.block().equals(home) && hitNear.fraction()<0.10,
                    "Fast glide tunneled through the local sheet");
            SilkTransit route = SilkTransit.begin(viewer,feet,jump,0);
            helper.assertTrue(route!=null,"Missing launch");
            checkMotion(helper,viewer,route);
            SilkTransit.clear(viewer);
            viewer.setPos(center);
            var reverse = SilkTransit.begin(viewer,center,jump,0);
            helper.assertTrue(reverse!=null,"Missing return path");
            checkMotion(helper,viewer,reverse);
            SilkTransit.clear(viewer);
            viewer.setPos(feet);
            Vec3 above = feet.add(0,1.62,0);
            Vec3 look = SilkSurface.warp(above,center.subtract(above),0).normalize();
            var hit = SilkFolds.pick(viewer,above,look,14,3,0,1);
            helper.assertTrue(hit instanceof BlockHitResult block && block.getBlockPos().equals(floor)
                    && block.getDirection()==Direction.UP,"Wrong folded pick");
            level.setBlock(floor.above(2),Blocks.CALCITE.defaultBlockState(),2);
            helper.assertTrue(SilkTransit.begin(viewer,feet,jump,0)==null,"Blocked landing accepted");
            level.setBlock(floor.above(2),Blocks.AIR.defaultBlockState(),2);
            level.setBlock(floor,Blocks.AIR.defaultBlockState(),2);
            helper.assertTrue(SilkTransit.begin(viewer,feet,jump,0)==null,"Air caught a jump");
        } finally {
            level.setBlock(floor,Blocks.AIR.defaultBlockState(),2);
            level.setBlock(floor.above(2),Blocks.AIR.defaultBlockState(),2);
            for (int n=0;n<SilkTerrain.THICKNESS;n++) level.setBlock(home.below(n),Blocks.AIR.defaultBlockState(),2);
        }
    }

    private static void checkMotion(GameTestHelper helper, net.minecraft.world.entity.player.Player viewer, SilkTransit route) {
        double distance = 0, speed = 0.42;
        var pose = route.pose(0,1.62,0);
        int ticks = 0;
        while (distance < route.span && ticks < 60) {
            speed = route.nextSpeed(viewer,distance,speed,0);
            distance = Math.min(route.span,distance+speed);
            var next = route.pose(distance/route.span,1.62,0);
            helper.assertTrue(next.center().distanceTo(pose.center())<0.9,"Eye jumped");
            helper.assertTrue(next.up().dot(pose.up())>0.90,"Abrupt roll");
            pose = next;
            ticks++;
        }
        helper.assertTrue(ticks>=10 && ticks<60,"Invalid crossing duration");
        helper.assertTrue(pose.center().distanceTo(SilkSurface.world(route.end.add(0,1.62,0),0))<1e-5,
                "Landing eye discontinuity");
        Vec3 velocity = new Vec3(0,-0.35,1);
        for (int i=0;i<80;i++) velocity = SilkFlight.glide(velocity,new Vec3(0,0,1),new Vec3(0,-0.08,0));
        helper.assertTrue(velocity.z>0.5 && velocity.y<0 && velocity.x==0,"Glide drift");
    }

    private static void checkFlight(GameTestHelper helper) {
        Vec3 dive=new Vec3(0,-100,0);
        while (SilkSurface.world(dive,0).y<=100 && dive.x<4096) dive=dive.add(64,0,0);
        double altitude=SilkSurface.world(dive,0).y;
        helper.assertTrue(altitude>100 && SilkFlight.proxyHeight(dive.y,altitude,0)>=0,
                "A high shelf allowed a false void death");
        helper.assertTrue(SilkFlight.proxyHeight(54,36,0)==54,"Proxy lifted an underside landing");
        helper.assertTrue(SilkFlight.proxyHeight(54,-70,0)==-70,"A real void fall was blocked");
        for (double t : new double[]{0,1.2,4.5}) {
            for (int x=0; x<=SilkLayout.CELL; x+=4) {
                Vec3 feet = new Vec3(x,67,4);
                Vec3 origin = SilkSurface.world(feet,t);
                var frame = SilkSurface.frame(x,4,t);
                Vec3 velocity = frame.global(new Vec3(0.55,0.03,1.9));
                Vec3 target = origin.add(velocity);
                Vec3 storage=SilkSurface.inverse(target,feet,t);
                helper.assertTrue(SilkSurface.world(storage,t).distanceTo(target)<0.02,"Local inverse deviated "+feet+" -> "+storage+" buf="+SilkSurface.layout().buffer(x,4));
                Vec3 chart=SilkSurface.chart(origin,t);
                helper.assertTrue(chart.subtract(feet).horizontalDistance()<192,"Outside spatial bounds");
                Vec3 high=feet.add(0,7,0);
                Vec3 a=SilkSurface.world(high.add(-0.1,0,0),t);
                Vec3 b=SilkSurface.world(high.add(0.1,0,0),t);
                helper.assertTrue(b.subtract(a).dot(frame.right())>0.05,"Reversing flight projection "+feet+" dot="+b.subtract(a).dot(frame.right()));
            }
        }
    }
}
