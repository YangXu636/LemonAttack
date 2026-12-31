package top.xuyangjerry.mcmod.lemonattack.neoforge.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.alchemy.Potion;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import top.xuyangjerry.mcmod.lemonattack.neoforge.LemonAttack;

public class ModPotions {
    public static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(Registries.POTION, LemonAttack.MODID);

    // 酸药水：30 秒 I 级
    public static final DeferredHolder<Potion, Potion> SOUR = POTIONS.register("sour",
            () -> new Potion("sour", new MobEffectInstance(ModEffects.SOUR, 600)));

    // 红石延长：90 秒 I 级
    public static final DeferredHolder<Potion, Potion> LONG_SOUR = POTIONS.register("long_sour",
            () -> new Potion("long_sour", new MobEffectInstance(ModEffects.SOUR, 1800)));

    // 荧石升级：30 秒 II 级
    public static final DeferredHolder<Potion, Potion> STRONG_SOUR = POTIONS.register("strong_sour",
            () -> new Potion("strong_sour", new MobEffectInstance(ModEffects.SOUR, 600, 1)));

    // 发酵蛛眼转化后的抗性提升药水，时长与等级和对应酸药水一致
    public static final DeferredHolder<Potion, Potion> RESISTANCE = POTIONS.register("resistance",
            () -> new Potion("resistance", new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600)));

    public static final DeferredHolder<Potion, Potion> LONG_RESISTANCE = POTIONS.register("long_resistance",
            () -> new Potion("long_resistance", new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1800)));

    public static final DeferredHolder<Potion, Potion> STRONG_RESISTANCE = POTIONS.register("strong_resistance",
            () -> new Potion("strong_resistance", new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600, 1)));
}
