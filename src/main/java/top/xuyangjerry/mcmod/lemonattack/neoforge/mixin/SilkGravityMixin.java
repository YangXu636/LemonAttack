package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface;

@Mixin(LivingEntity.class)
abstract class SilkGravityMixin {
    @Inject(method = "maxUpStep", at = @At("RETURN"), cancellable = true)
    private void lemonattack$step(CallbackInfoReturnable<Float> ci) {
        if ((Object)this instanceof Player p && SilkSurface.active(p.level()) && !p.isShiftKeyDown()
                && !p.isPassenger() && !p.isFallFlying() && !p.getAbilities().flying)
            ci.setReturnValue(Math.max(1.0f,ci.getReturnValue()));
    }
}
