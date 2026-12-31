package top.xuyangjerry.mcmod.lemonattack.neoforge.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

// 酸：负面效果，具体的额外魔法伤害在 ModEvents 中结算
public class SourEffect extends MobEffect {
    public SourEffect(MobEffectCategory category, int color) {
        super(category, color);
    }
}
