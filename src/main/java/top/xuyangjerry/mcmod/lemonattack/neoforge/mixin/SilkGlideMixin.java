package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.xuyangjerry.mcmod.lemonattack.neoforge.client.SilkCamera;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkFlight;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface;

@Mixin(PlayerRenderer.class)
abstract class SilkGlideMixin {
    @Inject(method="setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V",
            at=@At("HEAD"),cancellable=true)
    private void lemonattack$pose(AbstractClientPlayer player,PoseStack pose,float bob,float bodyYaw,
                                  float partial,float scale,CallbackInfo ci) {
        if (SilkCamera.inPreview() || !player.isFallFlying() || player.isAutoSpinAttack() || !player.isAlive()
                || !SilkSurface.active(player.level())) return;
        double t=SilkSurface.phase(player.level(),partial);
        var frame=SilkFlight.view(player,player.getEyePosition(partial),t,partial);
        var motion=frame.local(SilkFlight.mappedMotion(player,t,partial));
        var look=player.getViewVector(partial);
        var direction=motion.lengthSqr()<1e-6 ? look : motion.normalize();
        // Aim the body's long axis along the actual glide. Transport the
        // wings from the look frame so vertical dives keep a stable roll.
        var glide=new Quaternionf().rotationTo(look.toVector3f(),direction.toVector3f())
                .rotateY((180-player.getViewYRot(partial))*Mth.DEG_TO_RAD)
                .rotateX((-90-player.getViewXRot(partial))*Mth.DEG_TO_RAD);
        float ticks=player.getFallFlyingTicks()+partial;
        var upright=new Quaternionf().rotationY((180-bodyYaw)*Mth.DEG_TO_RAD);
        pose.mulPose(upright.slerp(glide,Math.min(1,ticks*ticks/100)));
        ci.cancel();
    }
}
