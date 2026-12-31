package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkPlacement;

@Mixin(BucketItem.class)
abstract class SilkBucketMixin {
    // Fluid placement bypasses NeoForge's block snapshot capture.
    @Inject(method="emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/item/ItemStack;)Z",
            at=@At("HEAD"),cancellable=true)
    private void lemonattack$empty(Player player,Level level,BlockPos pos,BlockHitResult hit,ItemStack stack,
                                   CallbackInfoReturnable<Boolean> ci) {
        if (SilkPlacement.denied(level,player)) ci.setReturnValue(false);
    }
}
