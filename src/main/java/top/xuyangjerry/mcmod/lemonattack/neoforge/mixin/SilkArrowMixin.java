package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkFolds;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface;

@Mixin(AbstractArrow.class)
abstract class SilkArrowMixin {
    @Shadow protected boolean inGround;
    @Shadow protected abstract boolean canHitEntity(net.minecraft.world.entity.Entity entity);

    // Rebase only if the other sheet contains the first impact. Vanilla handles the actual hit.
    @Inject(method = "tick", at = @At("HEAD"))
    private void lemonattack$cross(CallbackInfo ci) {
        AbstractArrow arrow = (AbstractArrow)(Object)this;
        var level = arrow.level();
        if (inGround || level.isClientSide || !SilkSurface.active(level) || arrow.isNoPhysics()) return;
        Vec3 velocity = arrow.getDeltaMovement();
        if (velocity.lengthSqr() < 1e-6) return;
        double t = SilkSurface.phase(level,0);
        Vec3 start = arrow.position();
        var branches = SilkFolds.branches(start,t);
        if (branches.isEmpty()) return;
        var local = ProjectileUtil.getHitResultOnMoveVector(arrow,this::canHitEntity);
        double best = local.getType() == HitResult.Type.MISS ? 1 : start.distanceTo(local.getLocation())/velocity.length();
        Vec3 target = SilkSurface.world(start,t).add(SilkSurface.frame(start,t).global(velocity));
        Vec3 dest = null, motion = null;
        for (Vec3 branch : branches) {
            if (!level.hasChunkAt(net.minecraft.core.BlockPos.containing(branch))) continue;
            Vec3 end = SilkSurface.inverse(target,branch,t);
            Vec3 step = end.subtract(branch);
            if (step.length() > 3*velocity.length() || SilkSurface.world(end,t).distanceToSqr(target)>1e-5) continue;
            var block = level.clip(new ClipContext(branch,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,arrow));
            var entity = ProjectileUtil.getEntityHitResult(arrow,branch,block.getLocation(),
                    new net.minecraft.world.phys.AABB(branch,end).inflate(1),this::canHitEntity,step.lengthSqr());
            HitResult hit = entity == null ? block : entity;
            if (hit.getType() == HitResult.Type.MISS) continue;
            double fraction = branch.distanceTo(hit.getLocation())/step.length();
            if (fraction < best) {
                best = fraction;
                dest = branch;
                motion = step;
            }
        }
        if (dest != null) {
            arrow.setPos(dest);
            arrow.setDeltaMovement(motion);
            arrow.hurtMarked = true;
        }
    }
}
