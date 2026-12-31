package top.xuyangjerry.mcmod.lemonattack.neoforge.event;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModDataComponents;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.AcidForgedBlocks;

// 方块版的“酸味锻造”：放置时记录、破坏时清除、定型后每隔一段时间冒金色火花
public class AcidForgedBlockEvents {
    private static final int PARTICLE_INTERVAL = 20;
    private static final int PARTICLE_BUDGET = 64;
    private static int tickCounter;

    public static void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!(event.getEntity() instanceof LivingEntity living)) {
            return;
        }
        ItemStack held = living.getMainHandItem();
        if (!held.has(ModDataComponents.ACID_FORGED.get())) {
            return;
        }
        AcidForgedBlocks.get(level).add(event.getPos());
    }

    public static void onBlockBroken(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        AcidForgedBlocks.get(level).remove(event.getPos());
    }

    // 粒子由服务端下发，客户端不用额外同步
    public static void onServerTick(ServerTickEvent.Post event) {
        if (++tickCounter < PARTICLE_INTERVAL) {
            return;
        }
        tickCounter = 0;
        for (ServerLevel level : event.getServer().getAllLevels()) {
            AcidForgedBlocks data = AcidForgedBlocks.get(level);
            if (data.positions().isEmpty()) {
                continue;
            }
            List<BlockPos> stale = new ArrayList<>();
            int sent = 0;
            for (BlockPos pos : data.positions()) {
                if (sent >= PARTICLE_BUDGET) {
                    break;
                }
                BlockState state = level.getBlockState(pos);
                if (state.isAir()) {
                    stale.add(pos);
                    continue;
                }
                sent++;
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                        pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                        1, 0.3, 0.3, 0.3, 0.0);
            }
            stale.forEach(data::remove);
        }
    }
}
