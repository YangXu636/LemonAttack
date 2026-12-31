package top.xuyangjerry.mcmod.lemonattack.neoforge.item;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModBlocks;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModEffects;

public class LemonItem extends Item {
    private static final int SOUR_DURATION = 200; // 10 秒

    public LemonItem(Properties properties) {
        super(properties);
    }

    // 对耕地右键种下柠檬（潜行时不种植，方便边种边吃）
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player != null && player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos().above();
        if (level.getBlockState(pos).isAir()
                && ModBlocks.LEMON_CROP.get().defaultBlockState().canSurvive(level, pos)) {
            if (!level.isClientSide) {
                level.setBlockAndUpdate(pos, ModBlocks.LEMON_CROP.get().defaultBlockState());
                level.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0F, 1.0F);
                if (player == null || !player.getAbilities().instabuild) {
                    context.getItemInHand().shrink(1);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useOn(context);
    }

    // 吃下后获得 10 秒酸
    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide) {
            entity.addEffect(new MobEffectInstance(ModEffects.SOUR, SOUR_DURATION, 0));
        }
        return result;
    }
}
