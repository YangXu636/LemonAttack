package top.xuyangjerry.mcmod.lemonattack.neoforge.item;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

// 柠檬水：和蜂蜜瓶一样是普通食物物品（不是药水），喝的动作、无饱食度限制、喝完返还玻璃瓶
public class LemonadeItem extends Item {
    private static final int HASTE_DURATION = 1200; // 60 秒
    private static final int SPEED_DURATION = 600; // 30 秒
    private static final int DRINK_DURATION = 40; // 同蜂蜜瓶

    public LemonadeItem(Properties properties) {
        super(properties);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return DRINK_DURATION;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        // 玻璃瓶由 FoodProperties.usingConvertsTo 处理
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide) {
            entity.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, HASTE_DURATION, 1));
            entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, SPEED_DURATION, 1));
        }
        return result;
    }
}
