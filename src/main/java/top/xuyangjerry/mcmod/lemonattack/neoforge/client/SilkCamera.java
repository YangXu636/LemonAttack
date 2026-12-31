package top.xuyangjerry.mcmod.lemonattack.neoforge.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkFlight;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface.Frame;

public final class SilkCamera {
    private SilkCamera() {}

    // Render thread only. The world still renders behind an open inventory.
    private static int previewDepth;

    public static boolean inPreview() {
        return previewDepth>0;
    }

    public static void drawPreview(Runnable draw) {
        previewDepth++;
        try {
            draw.run();
        } finally {
            previewDepth--;
        }
    }

    public static Frame pose(Vec3 camera, double time) {
        var mc = Minecraft.getInstance();
        var p = mc.player;
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
        if (p != null && mc.getCameraEntity() == p) {
            Vec3 eye = p.getEyePosition(partial);
            Frame f = SilkFlight.view(p,eye,time,partial);
            return new Frame(f.center().add(f.global(camera.subtract(eye))),f.right(),f.up(),f.forward());
        }
        Frame f = SilkSurface.frame(camera,time);
        return new Frame(SilkSurface.world(camera,time),f.right(),f.up(),f.forward());
    }
}
