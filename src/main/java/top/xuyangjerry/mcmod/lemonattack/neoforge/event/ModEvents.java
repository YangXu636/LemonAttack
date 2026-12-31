package top.xuyangjerry.mcmod.lemonattack.neoforge.event;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import top.xuyangjerry.mcmod.lemonattack.neoforge.damage.ModDamageTypes;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModEffects;

public class ModEvents {
    // 带有酸效果的生物每次受伤，额外受到 (等级) 点魔法伤害
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide()) {
            return;
        }
        // 避免额外伤害再次触发自己
        if (event.getSource().is(ModDamageTypes.SOUR)) {
            return;
        }
        MobEffectInstance sour = entity.getEffect(ModEffects.SOUR);
        if (sour == null) {
            return;
        }
        entity.hurt(ModDamageTypes.sour(entity.level()), sour.getAmplifier() + 1);
    }
}
