package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkFlight;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkFolds;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface;

@Mixin(Player.class)
abstract class SilkReachMixin {
    @Inject(method = "canInteractWithBlock", at = @At("RETURN"), cancellable = true)
    private void lemonattack$block(BlockPos pos, double padding, CallbackInfoReturnable<Boolean> cir) {
        Player p = (Player)(Object)this;
        if (!SilkSurface.active(p.level()) || p.isSpectator()) return;
        double reach = p.blockInteractionRange() + padding;
        if (reach<=0 || p.level().getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)==null) {
            cir.setReturnValue(false);
            return;
        }
        // Open menus only require proximity. Breaking/using a block must
        // additionally hit its visible outline, even on the proxy sheet.
        if (padding>1) {
            var eye=SilkFlight.view(p,p.getEyePosition(),0,1);
            var center=SilkSurface.world(Vec3.atCenterOf(pos),0);
            cir.setReturnValue(center.distanceToSqr(eye.center())<(reach+0.9)*(reach+0.9));
            return;
        }
        HitResult hit = SilkFolds.pick(p,p.getEyePosition(),p.getLookAngle(),reach,p.entityInteractionRange(),
                SilkSurface.phase(p.level(),0),1);
        cir.setReturnValue(hit instanceof BlockHitResult b && b.getType()==HitResult.Type.BLOCK
                && b.getBlockPos().equals(pos));
    }

    @Inject(method = "canInteractWithEntity(Lnet/minecraft/world/phys/AABB;D)Z",
            at = @At("RETURN"), cancellable = true)
    private void lemonattack$entity(AABB box, double padding, CallbackInfoReturnable<Boolean> cir) {
        Player p = (Player)(Object)this;
        if (!SilkSurface.active(p.level()) || p.isSpectator() || padding>1) return;
        double reach = p.entityInteractionRange()+padding;
        if (reach <= 0) {
            cir.setReturnValue(false);
            return;
        }
        HitResult hit = SilkFolds.pick(p,p.getEyePosition(),p.getLookAngle(),p.blockInteractionRange(),reach,
                SilkSurface.phase(p.level(),0),1);
        cir.setReturnValue(hit instanceof EntityHitResult e && e.getEntity().getBoundingBox().equals(box));
    }
}
