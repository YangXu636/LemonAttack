package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkNetwork.Arc;


public final class SilkPaths implements DensityFunction.SimpleFunction {
    public static final DeferredRegister<MapCodec<? extends DensityFunction>> TYPES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, "lemonattack");
    private static final KeyDispatchDataCodec<SilkPaths> CODEC = KeyDispatchDataCodec.of(
            NoiseHolder.CODEC.fieldOf("noise").xmap(SilkPaths::new, paths -> paths.noise));

    static {
        TYPES.register("silk_paths", () -> CODEC.codec());
    }

    private final NoiseHolder noise;
    private final SilkLayout layout;
    private final ThreadLocal<Tile> current = new ThreadLocal<>();

    private SilkPaths(NoiseHolder noise) {
        this.noise = noise;
        // RandomState binds this noise to the world seed before any columns are sampled.
        layout=new SilkLayout(Double.doubleToLongBits(noise.getValue(31,17,57)));
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        NoiseHolder bound = visitor.visitNoise(noise);
        return visitor.apply(bound == noise ? this : new SilkPaths(bound));
    }

    private record Tile(int x, int z, List<SilkFork> forks, List<Arc> arcs, short[] tops) {}

    private Tile build(int tx,int tz) {
        int rx=tx>>3, rz=tz>>3;
        List<SilkFork> forks=new ArrayList<>();
        List<Arc> arcs=new ArrayList<>();
        layout.network(rx,rz).collect(tx*64+32,tz*64+32,forks,arcs);
        return new Tile(tx,tz,forks,arcs,new short[64*64*SilkTerrain.LAYERS]);
    }

    private static double join(double a, double b) {
        double overlap = Math.max(0, 6 - Math.abs(a - b));
        return Math.max(a, b) + overlap * overlap / 24;
    }

    static final class Column {
        double density = -32, height, weight;

        void add(double edge, double elevation) {
            density = join(density,edge);
            double w = Math.clamp((edge+6)/12,0,1);
            w = w*w*(3-2*w);
            height += elevation*w;
            weight += w;
        }

        int top() {
            if (density <= 0 || weight == 0) return -1;
            return Math.clamp(SilkTerrain.BASE+(int)Math.round(height/weight),SilkTerrain.MIN_TOP,SilkTerrain.MAX_TOP);
        }
    }

    static int roadTop(int x,int z,List<SilkFork> forks,List<Arc> arcs) {
        // Only the spawn needs a guaranteed landing footprint.
        if (Math.abs(x)<=8 && Math.abs(z)<=8 && x*x+z*z<=64) return SilkTerrain.BASE;
        for (var fork:forks) {
            double dx=x-fork.x,dz=z-fork.z;
            if (dx*dx+dz*dz<SilkFork.RADIUS*SilkFork.RADIUS)
                return fork.contains(dx,dz) ? SilkTerrain.BASE : -1;
        }
        Column column=new Column();
        for (Arc arc:arcs) arc.sample(x,z,column);
        return column.top();
    }

    @Override
    public double compute(FunctionContext point) {
        int y=point.blockY(), layer=SilkTerrain.index(y);
        if (y<SilkTerrain.bottom(layer) || y>=SilkTerrain.upper(layer)) return -1;
        int x = point.blockX(), z = point.blockZ();
        int tx = Math.floorDiv(x, 64), tz = Math.floorDiv(z, 64);
        Tile tile = current.get();
        if (tile == null || tile.x != tx || tile.z != tz) {
            tile = build(tx, tz);
            current.set(tile);
        }
        // Cache only the height, never the Y-dependent density.
        int index = (x&63) | ((z&63)<<6) | (layer<<12);
        int top = tile.tops[index];
        if (top==0 && layer>0) {
            top=layout.strand(layer).occupied(x+0.5,z+0.5) ? SilkTerrain.datum(layer) : -1;
            tile.tops[index]=(short)top;
        } else if (top == 0) {
            tile.tops[index]=(short)(top=roadTop(x,z,tile.forks,tile.arcs));
        }
        return top > 0 && y < top && y >= top-SilkTerrain.THICKNESS ? 1 : -1;
    }

    @Override public double minValue() { return -1; }
    @Override public double maxValue() { return 1; }
    @Override public KeyDispatchDataCodec<SilkPaths> codec() { return CODEC; }
}
