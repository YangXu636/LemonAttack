package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkPlacement;

@Mixin(BlockItem.class)
abstract class SilkPlacementMixin {
    @Inject(method="place",at=@At("HEAD"),cancellable=true)
    private void lemonattack$place(BlockPlaceContext context,CallbackInfoReturnable<InteractionResult> ci) {
        if (SilkPlacement.denied(context.getLevel(),context.getPlayer())) ci.setReturnValue(InteractionResult.FAIL);
    }
}
