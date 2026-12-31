package top.xuyangjerry.mcmod.lemonattack.neoforge.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import top.xuyangjerry.mcmod.lemonattack.neoforge.LemonAttack;
import top.xuyangjerry.mcmod.lemonattack.neoforge.effect.GrimaceEffect;
import top.xuyangjerry.mcmod.lemonattack.neoforge.effect.SourEffect;

public class ModEffects {
    public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, LemonAttack.MODID);

    // 酸：负面效果，每次受伤额外受到等级点魔法伤害
    public static final DeferredHolder<MobEffect, SourEffect> SOUR = MOB_EFFECTS.register("sour",
            () -> new SourEffect(MobEffectCategory.HARMFUL, 0xE8F020));

    // 面容扭曲：纯视觉效果，期间头部顶点下陷
    public static final DeferredHolder<MobEffect, GrimaceEffect> GRIMACE = MOB_EFFECTS.register("grimace",
            () -> new GrimaceEffect(MobEffectCategory.HARMFUL, 0xF7E96B));
}
