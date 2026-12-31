package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.xuyangjerry.mcmod.lemonattack.neoforge.client.AcidGlintRenderTypes;
import top.xuyangjerry.mcmod.lemonattack.neoforge.client.AcidGlintState;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModDataComponents;

// 盔甲的酸味锻造光效：
// 1. 渲染某件盔甲期间把「当前盔甲是否带酸味」放进 AcidGlintState；
// 2. 把 hasFoil() 强制为 true —— 没附魔也要画光效；
// 3. renderGlint 换成金色的 ACID_GLINT（有附魔时也只显示金色，优先级高于附魔）。
// 注意：renderArmorPiece 有两个重载，真正干活的是 12 个参数的那个（6 参版本已弃用且只是转发）。
@Mixin(HumanoidArmorLayer.class)
public class HumanoidArmorLayerMixin {
    private static final String RENDER_ARMOR_PIECE = "renderArmorPiece("
            + "Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/MultiBufferSource;"
            + "Lnet/minecraft/world/entity/LivingEntity;"
            + "Lnet/minecraft/world/entity/EquipmentSlot;"
            + "ILnet/minecraft/client/model/HumanoidModel;"
            + "FFFFFF)V";

    @Inject(method = RENDER_ARMOR_PIECE, at = @At("HEAD"))
    private void lemonattack$beginArmorGlint(PoseStack poseStack, MultiBufferSource buffer, LivingEntity entity,
            EquipmentSlot slot, int packedLight, HumanoidModel<?> model, float limbSwing, float limbSwingAmount,
            float partialTick, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        AcidGlintState.set(entity.getItemBySlot(slot).has(ModDataComponents.ACID_FORGED.get()));
    }

    @Inject(method = RENDER_ARMOR_PIECE, at = @At("RETURN"))
    private void lemonattack$endArmorGlint(PoseStack poseStack, MultiBufferSource buffer, LivingEntity entity,
            EquipmentSlot slot, int packedLight, HumanoidModel<?> model, float limbSwing, float limbSwingAmount,
            float partialTick, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        AcidGlintState.set(false);
    }

    // 带酸味时即使没有附魔也要画光效（重定向 hasFoil 的返回值）
    @Redirect(method = RENDER_ARMOR_PIECE, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hasFoil()Z"))
    private boolean lemonattack$forceFoilForAcid(ItemStack stack) {
        return stack.hasFoil() || AcidGlintState.isActive();
    }

    @Inject(method = "renderGlint(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/model/Model;)V", at = @At("HEAD"), cancellable = true)
    private void lemonattack$goldArmorGlint(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
            Model model, CallbackInfo ci) {
        if (AcidGlintState.isActive()) {
            model.renderToBuffer(poseStack, buffer.getBuffer(AcidGlintRenderTypes.ACID_ARMOR_GLINT), packedLight,
                    OverlayTexture.NO_OVERLAY);
            ci.cancel();
        }
    }
}
