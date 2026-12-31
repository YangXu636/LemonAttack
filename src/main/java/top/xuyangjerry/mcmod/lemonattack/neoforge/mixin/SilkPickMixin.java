package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface;
import net.minecraft.client.renderer.GameRenderer;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkFolds;
import net.minecraft.world.phys.HitResult;

@Mixin(GameRenderer.class)
abstract class SilkPickMixin {
    @Inject(method = "pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;",
            at = @At("HEAD"), cancellable = true)
    private void lemonattack$pick(Entity viewer, double blocks, double entities, float partial,
                                  CallbackInfoReturnable<HitResult> result) {
        var level = viewer.level();
        if (!SilkSurface.active(level)) return;
        Vec3 eye = viewer.getEyePosition(partial);
        Vec3 look = viewer.getViewVector(partial);
        double t = SilkSurface.phase(level, partial);
        result.setReturnValue(SilkFolds.pick(viewer,eye,look,blocks,entities,t,partial));
    }
}
