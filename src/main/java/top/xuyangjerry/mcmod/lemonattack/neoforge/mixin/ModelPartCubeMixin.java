package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.model.geom.ModelPart;
import top.xuyangjerry.mcmod.lemonattack.neoforge.client.GrimaceShape;

// 面容扭曲：在立方体编译前变形顶点，编译完立刻复原，保证一定成对
@Mixin(ModelPart.Cube.class)
public class ModelPartCubeMixin {
    @Shadow
    @Final
    private ModelPart.Polygon[] polygons;

    @Inject(method = "compile", at = @At("HEAD"))
    private void lemonattack$beginGrimace(PoseStack.Pose pose, VertexConsumer consumer, int packedLight,
            int packedOverlay, int color, CallbackInfo ci) {
        GrimaceShape.begin((ModelPart.Cube) (Object) this, this.polygons);
    }

    @Inject(method = "compile", at = @At("RETURN"))
    private void lemonattack$endGrimace(PoseStack.Pose pose, VertexConsumer consumer, int packedLight,
            int packedOverlay, int color, CallbackInfo ci) {
        GrimaceShape.end();
    }
}
