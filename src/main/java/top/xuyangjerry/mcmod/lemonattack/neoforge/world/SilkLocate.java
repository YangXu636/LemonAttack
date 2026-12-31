package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class SilkLocate {
    private SilkLocate() {}

    public static void register(RegisterCommandsEvent event) {
        var command=Commands.literal("silkfold").requires(s -> s.hasPermission(2))
                .executes(ctx->locate(ctx.getSource(),SilkJunction.Kind.PINCH));
        for (var kind:SilkJunction.Kind.values()) {
            command.then(Commands.literal(kind.name().toLowerCase(java.util.Locale.ROOT))
                    .executes(ctx->locate(ctx.getSource(),kind)));
        }
        event.getDispatcher().register(command);
    }

    private static int locate(net.minecraft.commands.CommandSourceStack source,SilkJunction.Kind kind) {
        var level=source.getLevel();
        if (!SilkSurface.active(level)) {
            source.sendFailure(Component.literal("请在丝绸维度中使用 /silkfold"));
            return 0;
        }
        var chunks=level.getChunkSource();
        var density=chunks.randomState().router().finalDensity();
        double t=SilkSurface.phase(level,0);
        Vec3 target=find(source.getPosition(),t,(x,z)->{
            var chunk=chunks.getChunkNow(x>>4,z>>4);
            if (chunk==null) return generatedTop(density,x,z);
            int top=SilkTerrain.top(chunk,new BlockPos.MutableBlockPos(),x,z);
            if (top<SilkTerrain.MIN_TOP) return SilkTerrain.EMPTY;
            BlockPos floor=new BlockPos(x,top-1,z);
            return chunk.getBlockState(floor.above()).isAir()
                    && chunk.getBlockState(floor.above(2)).isAir() ? top : SilkTerrain.EMPTY;
        },kind);
        String name=switch(kind) {
            case PINCH -> "双路交会点";
            case FLAT -> "普通四岔路口";
            case BRIDGE -> "立交";
            case WEAVE -> "X 型编织段";
        };
        if (target==null) {
            source.sendFailure(Component.literal("附近暂时没有找到可落脚的"+name+"。"));
            return 0;
        }
        String command="/tp @s "+target.x+" "+target.y+" "+target.z;
        String hint=kind==SilkJunction.Kind.PINCH ? "到达后关闭飞行，抬头确认对面有路，再原地跳跃。" : "";
        source.sendSuccess(()->Component.literal(name+" "+command+"。点击填入命令。"+hint+"未加载区域按种子估算。")
                .withStyle(style->style.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND,command))),false);
        return 1;
    }

    static int generatedTop(DensityFunction density, int x, int z) {
        return generatedTop(density,x,z,0);
    }

    static int generatedTop(DensityFunction density,int x,int z,int layer) {
        // The possible tops span more than the thickness. No single
        // probe height can distinguish every occupied column from air.
        for (int top=SilkTerrain.upper(layer);top>=SilkTerrain.MIN_TOP+layer*SilkTerrain.STRIDE;top--)
            if (density.compute(new DensityFunction.SinglePointContext(x,top-1,z))>0) return top;
        return SilkTerrain.EMPTY;
    }

    // Probe actual blocks at both ends. Unloaded columns use exactly the
    // same seed and lane descriptors as world generation, without tickets.
    static Vec3 find(Vec3 origin,double t,SilkTransit.Heights heights) {
        return find(origin,t,heights,SilkJunction.Kind.PINCH);
    }

    static Vec3 find(Vec3 origin,double t,SilkTransit.Heights heights,SilkJunction.Kind kind) {
        var layout=SilkSurface.layout();
        var home=layout.at(origin.x,origin.z);
        Vec3 closest=null;
        double best=Double.POSITIVE_INFINITY;
        int radius=kind==SilkJunction.Kind.PINCH ? 1 : 2;
        for (int i=home.i()-radius;i<=home.i()+radius;i++) for (int j=home.j()-radius;j<=home.j()+radius;j++) {
            var p=layout.pair(i,j);
            if (p.junction().kind()!=kind) continue;
            for (int side:new int[]{-1,1}) {
                double u=kind==SilkJunction.Kind.FLAT ? 0 : side*SilkLayout.LANE;
                Vec3 center=p.point(u,0);
                double d=center.subtract(origin).horizontalDistanceSqr();
                if (d>=best) continue;
                for (int offset:new int[]{0,2,-2,4,-4,6,-6}) {
                    Vec3 at=p.point(u,offset);
                    int x=(int)Math.floor(at.x),z=(int)Math.floor(at.z);
                    int top=heights.top(x,z);
                    if (top<SilkTerrain.MIN_TOP || top>SilkTerrain.MAX_TOP) continue;
                    Vec3 candidate=new Vec3(x+0.5,top,z+0.5);
                    if (!flat(candidate,heights)) continue;
                    if (kind==SilkJunction.Kind.PINCH) {
                        Vec3 other=SilkTransit.destination(candidate,t,heights);
                        if (other==null || !flat(other,heights)) continue;
                    }
                    closest=candidate;
                    best=d;
                    break;
                }
            }
        }
        return closest;
    }

    private static boolean flat(Vec3 at,SilkTransit.Heights heights) {
        int x=(int)Math.floor(at.x),z=(int)Math.floor(at.z);
        return heights.top(x+1,z)==at.y && heights.top(x-1,z)==at.y
                && heights.top(x,z+1)==at.y && heights.top(x,z-1)==at.y;
    }
}
