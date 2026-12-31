package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkFlight;

@Mixin(Player.class)
abstract class SilkTravelMixin {
    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void lemonattack$travel(Vec3 input, CallbackInfo ci) {
        if (SilkFlight.travel((Player)(Object)this,input)) ci.cancel();
    }
}
