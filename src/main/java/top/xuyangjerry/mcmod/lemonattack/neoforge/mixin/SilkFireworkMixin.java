package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import top.xuyangjerry.mcmod.lemonattack.neoforge.client.SilkTrail;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkFlight;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface;

@Mixin(FireworkRocketEntity.class)
abstract class SilkFireworkMixin {
    @Shadow private LivingEntity attachedToEntity;

    @Redirect(method="tick",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private void lemonattack$exhaust(Level level,ParticleOptions type,double x,double y,double z,
                                     double dx,double dy,double dz) {
        if (!(attachedToEntity instanceof Player player) || !player.isFallFlying() || !SilkSurface.active(level)) {
            level.addParticle(type,x,y,z,dx,dy,dz);
            return;
        }
        double t=SilkSurface.phase(level,1);
        var frame=SilkFlight.view(player,player.getEyePosition(),t,1);
        var motion=SilkFlight.mappedMotion(player,t,1);
        var axis=motion.lengthSqr()<1e-6 ? frame.global(player.getLookAngle()) : motion.normalize();
        // Offset the nozzle from the chase camera's center line.
        var side=axis.cross(frame.up());
        if (side.lengthSqr()<0.01) side=frame.right().scale(-1);
        var origin=frame.center().subtract(axis.scale(0.55)).add(side.normalize().scale(0.32));
        var mc=Minecraft.getInstance();
        if (mc.player==null || origin.distanceToSqr(SilkFlight.view(mc.player,mc.player.getEyePosition(),t,1).center())>32*32) return;
        var spread=frame.right().scale(dx).add(frame.up().scale(dz));
        var exhaust=spread.subtract(axis.scale(spread.dot(axis)+Math.clamp(motion.length()*0.3,0.12,0.6)));
        var spark=mc.particleEngine.createParticle(type,origin.x,origin.y,origin.z,exhaust.x,exhaust.y,exhaust.z);
        if (spark instanceof SilkTrail trail) trail.lemonattack$markTrail();
    }
}
