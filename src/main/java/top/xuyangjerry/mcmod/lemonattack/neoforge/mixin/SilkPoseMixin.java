package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkPose;

@Mixin(LocalPlayer.class)
abstract class SilkPoseMixin {
    // Order the view sample after the movement and rotation it describes.
    @Inject(method="sendPosition",at=@At("TAIL"))
    private void lemonattack$sendPose(CallbackInfo ci) {
        SilkPose.send((LocalPlayer)(Object)this);
    }
}
