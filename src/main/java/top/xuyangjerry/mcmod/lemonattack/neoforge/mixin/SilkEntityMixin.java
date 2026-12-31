package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkFlight;
import top.xuyangjerry.mcmod.lemonattack.neoforge.client.SilkCamera;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface;

@Mixin(EntityRenderDispatcher.class)
abstract class SilkEntityMixin {
    @Redirect(method = "render", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V"))
    private void lemonattack$warpEntity(PoseStack stack, double x, double y, double z,
            Entity entity, double rx, double ry, double rz, float yaw, float partial,
            PoseStack renderStack, MultiBufferSource buffers, int light) {
        var mc = Minecraft.getInstance();
        if (SilkCamera.inPreview() || !SilkSurface.active(mc.level)) {
            stack.translate(x,y,z);
            return;
        }
        var camera = mc.gameRenderer.getMainCamera().getPosition();
        double t = SilkSurface.phase(mc.level, mc.getTimer().getGameTimeDeltaPartialTick(false));
        var eye = SilkCamera.pose(camera,t);
        Vec3 position=SilkSurface.world(camera.add(x,y,z),t);
        var body = SilkSurface.frame(camera.add(x,y,z),t);
        if (entity==mc.player) {
            body=SilkFlight.view(mc.player,mc.player.getEyePosition(partial),t,partial);
            position=body.center().subtract(body.up().scale(mc.player.getEyeHeight()));
        }
        Vec3 warped = eye.local(position.subtract(eye.center()));
        stack.translate(warped.x, warped.y, warped.z);
        Matrix3f rotation = new Matrix3f().setColumn(0,eye.local(body.right()).toVector3f())
                .setColumn(1,eye.local(body.up()).toVector3f()).setColumn(2,eye.local(body.forward()).toVector3f());
        stack.mulPose(new Quaternionf().setFromNormalized(rotation));
    }
}
