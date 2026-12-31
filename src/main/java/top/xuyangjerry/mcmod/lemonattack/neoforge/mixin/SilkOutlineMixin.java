package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import top.xuyangjerry.mcmod.lemonattack.neoforge.client.SilkCamera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;

@Mixin(LevelRenderer.class)
abstract class SilkOutlineMixin {
    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void lemonattack$clouds(CallbackInfo ci) {
        if (SilkSurface.active(Minecraft.getInstance().level)) ci.cancel();
    }

    @Inject(method = "renderHitOutline", at = @At("HEAD"), cancellable = true)
    private void lemonattack$outline(PoseStack stack, VertexConsumer lines, Entity viewer,
            double x, double y, double z, BlockPos pos, BlockState state, CallbackInfo ci) {
        if (!SilkSurface.active(viewer.level())) return;
        ci.cancel();
        Vec3 camera = new Vec3(x, y, z);
        double t = SilkSurface.phase(viewer.level(), Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        var eye = SilkCamera.pose(camera,t);
        var pose = stack.last();
        state.getShape(viewer.level(), pos, CollisionContext.of(viewer)).forAllEdges((a,b,c,d,e,f) -> {
            Vec3 start = new Vec3(pos.getX()+a, pos.getY()+b, pos.getZ()+c);
            Vec3 end = new Vec3(pos.getX()+d, pos.getY()+e, pos.getZ()+f);
            start = eye.local(SilkSurface.world(start,t).subtract(eye.center()));
            end = eye.local(SilkSurface.world(end,t).subtract(eye.center()));
            Vec3 n = end.subtract(start).normalize();
            lines.addVertex(pose, (float)start.x, (float)start.y, (float)start.z)
                    .setColor(0,0,0,102).setNormal(pose, (float)n.x, (float)n.y, (float)n.z);
            lines.addVertex(pose, (float)end.x, (float)end.y, (float)end.z)
                    .setColor(0,0,0,102).setNormal(pose, (float)n.x, (float)n.y, (float)n.z);
        });
    }
}
