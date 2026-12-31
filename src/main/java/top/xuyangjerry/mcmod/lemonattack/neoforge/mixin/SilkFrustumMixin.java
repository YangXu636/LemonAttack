package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface;

@Mixin(Frustum.class)
abstract class SilkFrustumMixin {
    // A section behind the physical camera can fold into the foreground.
    @Inject(method = "isVisible", at = @At("HEAD"), cancellable = true)
    private void lemonattack$folds(AABB box, CallbackInfoReturnable<Boolean> cir) {
        if (SilkSurface.active(Minecraft.getInstance().level)) cir.setReturnValue(true);
    }
}
