package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import net.minecraft.client.Minecraft;
import top.xuyangjerry.mcmod.lemonattack.neoforge.client.SilkCamera;
import net.minecraft.client.renderer.ShaderInstance;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface;
import org.lwjgl.opengl.GL20;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShaderInstance.class)
abstract class SilkShaderMixin {
    @Unique private int lemonattack$right, lemonattack$up, lemonattack$forward, lemonattack$offset;
    @Unique private int lemonattack$silkLocation = -2;

    @Shadow public abstract int getId();

    @Inject(method = "apply", at = @At("RETURN"))
    private void lemonattack$setSilk(CallbackInfo ci) {
        if (lemonattack$silkLocation == -2) {
            lemonattack$offset = GL20.glGetUniformLocation(getId(), "LemonOffset");
            lemonattack$right = GL20.glGetUniformLocation(getId(), "LemonRight");
            lemonattack$up = GL20.glGetUniformLocation(getId(), "LemonUp");
            lemonattack$forward = GL20.glGetUniformLocation(getId(), "LemonForward");
            lemonattack$silkLocation = GL20.glGetUniformLocation(getId(), "LemonSilk");
        }
        if (lemonattack$silkLocation < 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (!SilkSurface.active(mc.level)) {
            GL20.glUniform4f(lemonattack$silkLocation, 0, 0, 0, 0);
            return;
        }
        var camera = mc.gameRenderer.getMainCamera().getPosition();
        float t = SilkSurface.phase(mc.level, mc.getTimer().getGameTimeDeltaPartialTick(false));
        var frame = SilkCamera.pose(camera,t);
        lemonattack$axis(lemonattack$offset,camera.subtract(frame.center()));
        lemonattack$axis(lemonattack$right, frame.right());
        lemonattack$axis(lemonattack$up, frame.up());
        lemonattack$axis(lemonattack$forward, frame.forward());
        GL20.glUniform4f(lemonattack$silkLocation, 0, 0, 0, 1);
    }

    @Unique
    private static void lemonattack$axis(int location, net.minecraft.world.phys.Vec3 v) {
        GL20.glUniform3f(location, (float)v.x, (float)v.y, (float)v.z);
    }
}
