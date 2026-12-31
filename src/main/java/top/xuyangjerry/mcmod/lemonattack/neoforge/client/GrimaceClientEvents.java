package top.xuyangjerry.mcmod.lemonattack.neoforge.client;

import net.minecraft.client.model.HumanoidModel;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModEffects;

// 面容扭曲：这里只负责开关形变标志；顶点变形/复原在 ModelPartCubeMixin + GrimaceShape 里成对完成
public class GrimaceClientEvents {
    public static void onRenderPre(RenderLivingEvent.Pre<?, ?> event) {
        boolean grimacing = event.getEntity().hasEffect(ModEffects.GRIMACE)
                && event.getRenderer().getModel() instanceof HumanoidModel<?>;
        GrimaceShape.setActive(grimacing);
    }

    public static void onRenderPost(RenderLivingEvent.Post<?, ?> event) {
        GrimaceShape.setActive(false);
        GrimaceShape.restore();
    }

    // 效果被移除的瞬间立刻复位
    public static void onEffectRemoved(MobEffectEvent.Remove event) {
        if (event.getEffect().is(ModEffects.GRIMACE)) {
            GrimaceShape.setActive(false);
            GrimaceShape.restore();
        }
    }

    // 兜底：每 tick 强制复原并关掉标志，防止任何一帧中断留下残留
    public static void onClientTick(ClientTickEvent.Post event) {
        GrimaceShape.setActive(false);
        GrimaceShape.restore();
    }
}
