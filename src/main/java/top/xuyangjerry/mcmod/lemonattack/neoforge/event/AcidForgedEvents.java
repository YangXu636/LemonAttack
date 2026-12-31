package top.xuyangjerry.mcmod.lemonattack.neoforge.event;

import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModDataComponents;

public class AcidForgedEvents {
    private static final int RESIST_DURATION = 200; // 10 秒

    // 吃下带酸味锻造的食物：额外获得 10 秒抗性提升 I
    public static void onItemUseFinish(LivingEntityUseItemEvent.Finish event) {
        ItemStack stack = event.getItem();
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide() || !stack.has(ModDataComponents.ACID_FORGED.get())) {
            return;
        }
        if (!stack.has(DataComponents.FOOD)) {
            return;
        }
        entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, RESIST_DURATION, 0));
    }

    // 装水的原版炼药锅：右键带酸味的物品，洗掉标记并消耗一格水
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!stack.has(ModDataComponents.ACID_FORGED.get())) {
            return;
        }
        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (!(state.getBlock() instanceof LayeredCauldronBlock)) {
            return;
        }
        int level = state.getValue(LayeredCauldronBlock.LEVEL);
        if (level <= 0) {
            return;
        }
        if (!event.getLevel().isClientSide()) {
            stack.remove(ModDataComponents.ACID_FORGED.get());
            stack.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
            LayeredCauldronBlock.lowerFillLevel(state, event.getLevel(), event.getPos());
            event.getLevel().playSound(null, event.getPos(), SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }
}
