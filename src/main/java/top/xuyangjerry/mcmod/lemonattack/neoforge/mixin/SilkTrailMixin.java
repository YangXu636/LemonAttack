package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.xuyangjerry.mcmod.lemonattack.neoforge.client.SilkCamera;
import top.xuyangjerry.mcmod.lemonattack.neoforge.client.SilkTrail;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface;

@Mixin(SingleQuadParticle.class)
abstract class SilkTrailMixin extends Particle implements SilkTrail {
    @Unique private boolean lemonattack$mapped;

    protected SilkTrailMixin(ClientLevel level,double x,double y,double z) { super(level,x,y,z); }

    @Shadow protected abstract void renderRotatedQuad(VertexConsumer buffer,Quaternionf rotation,
                                                      float x,float y,float z,float partial);

    @Override public void lemonattack$markTrail() {
        lemonattack$mapped=true;
        hasPhysics=false;
        gravity=0;
        setLifetime(16);
    }

    @Inject(method="renderRotatedQuad(Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/client/Camera;Lorg/joml/Quaternionf;F)V",
            at=@At("HEAD"),cancellable=true)
    private void lemonattack$renderTrail(VertexConsumer buffer,Camera camera,Quaternionf rotation,
                                         float partial,CallbackInfo ci) {
        if (!lemonattack$mapped) return;
        var eye=SilkCamera.pose(camera.getPosition(),SilkSurface.phase(level,partial));
        var point=new Vec3(Mth.lerp(partial,xo,x),Mth.lerp(partial,yo,y),Mth.lerp(partial,zo,z));
        var offset=eye.local(point.subtract(eye.center()));
        renderRotatedQuad(buffer,rotation,(float)offset.x,(float)offset.y,(float)offset.z,partial);
        ci.cancel();
    }
}
