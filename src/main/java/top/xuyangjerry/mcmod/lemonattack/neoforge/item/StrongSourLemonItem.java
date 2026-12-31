package top.xuyangjerry.mcmod.lemonattack.neoforge.item;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModEffects;

// 强酸柠檬：可食用，吃下获得 10 秒酸 II；不可种植，主要当材料用
public class StrongSourLemonItem extends Item {
    private static final int SOUR_DURATION = 200; // 10 秒
    private static final int SOUR_AMPLIFIER = 1; // 2 级
    private static final int GRIMACE_DURATION = 200; // 10 秒

    public StrongSourLemonItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide) {
            entity.addEffect(new MobEffectInstance(ModEffects.SOUR, SOUR_DURATION, SOUR_AMPLIFIER));
            entity.addEffect(new MobEffectInstance(ModEffects.GRIMACE, GRIMACE_DURATION, 0));
        }
        return result;
    }
}
