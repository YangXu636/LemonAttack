package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import top.xuyangjerry.mcmod.lemonattack.neoforge.LemonAttack;
import top.xuyangjerry.mcmod.lemonattack.neoforge.client.AcidGlintRenderTypes;
import top.xuyangjerry.mcmod.lemonattack.neoforge.client.AcidGlintState;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModDataComponents;

// 酸味锻造物品的金色光效。
// 原版这两个方法返回的是 VertexMultiConsumer(glintBuffer, 本体Buffer)，
// 必须保持同样的组合，否则只画光效层、物品本体就不见了。
@Mixin(ItemRenderer.class)
public class ItemRendererMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void lemonattack$beginAcidGlint(ItemStack stack, ItemDisplayContext displayContext, boolean leftHand,
            PoseStack poseStack, MultiBufferSource buffer, int light, int overlay, BakedModel model, CallbackInfo ci) {
        boolean acid = stack.has(ModDataComponents.ACID_FORGED.get());
        if (acid && AcidGlintState.shouldLogRender()) {
            LemonAttack.LOGGER.info("[lemonattack] render acid item: {} ctx={}", stack, displayContext);
        }
        AcidGlintState.set(acid);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void lemonattack$endAcidGlint(ItemStack stack, ItemDisplayContext displayContext, boolean leftHand,
            PoseStack poseStack, MultiBufferSource buffer, int light, int overlay, BakedModel model, CallbackInfo ci) {
        AcidGlintState.set(false);
    }

    @Inject(method = "getFoilBufferDirect", at = @At("HEAD"), cancellable = true)
    private static void lemonattack$acidGlintBufferDirect(MultiBufferSource buffer, RenderType renderType,
            boolean noEntity, boolean withGlint, CallbackInfoReturnable<VertexConsumer> cir) {
        if (AcidGlintState.isActive()) {
            if (AcidGlintState.shouldLogBuffer()) {
                LemonAttack.LOGGER.info("[lemonattack] acid glint buffer (direct) base={}", renderType);
            }
            cir.setReturnValue(VertexMultiConsumer.create(
                    buffer.getBuffer(AcidGlintRenderTypes.ACID_GLINT),
                    buffer.getBuffer(renderType)));
        }
    }

    @Inject(method = "getArmorFoilBuffer", at = @At("HEAD"), cancellable = true)
    private static void lemonattack$acidArmorFoil(MultiBufferSource buffer, RenderType renderType,
            boolean noEntity, CallbackInfoReturnable<VertexConsumer> cir) {
        if (AcidGlintState.isActive()) {
            cir.setReturnValue(VertexMultiConsumer.create(
                    buffer.getBuffer(AcidGlintRenderTypes.ACID_GLINT),
                    buffer.getBuffer(renderType)));
        }
    }

    @Inject(method = "getFoilBuffer", at = @At("HEAD"), cancellable = true)
    private static void lemonattack$acidGlintBuffer(MultiBufferSource buffer, RenderType renderType,
            boolean isItem, boolean glint, CallbackInfoReturnable<VertexConsumer> cir) {
        if (AcidGlintState.isActive()) {
            if (AcidGlintState.shouldLogBuffer()) {
                LemonAttack.LOGGER.info("[lemonattack] acid glint buffer base={}", renderType);
            }
            cir.setReturnValue(VertexMultiConsumer.create(
                    buffer.getBuffer(AcidGlintRenderTypes.ACID_GLINT),
                    buffer.getBuffer(renderType)));
        }
    }
}
