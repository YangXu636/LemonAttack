package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import top.xuyangjerry.mcmod.lemonattack.neoforge.client.SilkCamera;

@Mixin(InventoryScreen.class)
abstract class SilkInventoryMixin {
    // Both inventory screens render their mannequin through the world
    // dispatcher. Only its draw call uses the GUI's local coordinates.
    @ModifyArg(method="renderEntityInInventory",index=0,at=@At(value="INVOKE",
            target="Lcom/mojang/blaze3d/systems/RenderSystem;runAsFancy(Ljava/lang/Runnable;)V"))
    private static Runnable lemonattack$preview(Runnable draw) {
        return () -> SilkCamera.drawPreview(draw);
    }
}
