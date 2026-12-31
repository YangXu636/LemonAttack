package top.xuyangjerry.mcmod.lemonattack.neoforge.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

// 面容扭曲：纯视觉标记，头部形变在客户端 GrimaceClientEvents 里做
public class GrimaceEffect extends MobEffect {
    public GrimaceEffect(MobEffectCategory category, int color) {
        super(category, color);
    }
}
