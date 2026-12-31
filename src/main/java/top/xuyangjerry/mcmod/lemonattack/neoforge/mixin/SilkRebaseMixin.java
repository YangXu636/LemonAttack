package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkFlight;

@Mixin(ClientPacketListener.class)
abstract class SilkRebaseMixin {
    @Inject(method="handleMovePlayer",at=@At("TAIL"))
    private void lemonattack$restoreMotion(CallbackInfo ci) {
        var player=Minecraft.getInstance().player;
        if (player!=null) SilkFlight.finishRebase(player);
    }
}
