package top.xuyangjerry.mcmod.lemonattack.neoforge.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkTransit;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** A fixed celestial sphere in mapped space. It has no storage-Y horizon. */
public final class SilkSky extends DimensionSpecialEffects {
    private record Vertex(float x, float y, float z, int rgb) {}
    private final List<Vertex> vertices = new ArrayList<>();

    private final int backdrop;
    private long starSeed;

    public SilkSky() {
        super(Float.NaN,false,SkyType.NONE,false,false);
        for (int j=0;j<64;j++) for (int i=0;i<128;i++) {
            sky(i,j);
            sky(i+1,j);
            sky(i+1,j+1);
            sky(i,j+1);
        }
        backdrop=vertices.size();
    }

    private void stars(long seed) {
        if (seed==starSeed && vertices.size()>backdrop) return;
        starSeed=seed;
        vertices.subList(backdrop,vertices.size()).clear();
        Random stars = new Random(seed);
        for (int i=0;i<1080;i++) {
            double angle = stars.nextDouble(2*Math.PI);
            double y = stars.nextDouble(-1,1), r = Math.sqrt(1-y*y);
            Vec3 n = new Vec3(r*Math.cos(angle),y,r*Math.sin(angle));
            double size = 0.00076 + 0.0016*Math.pow(stars.nextDouble(),3);
            Vec3 u = new Vec3(-Math.sin(angle),0,Math.cos(angle)).scale(size);
            Vec3 v = n.cross(u);
            int light = stars.nextInt(78,176);
            int color = rgb(light,light+14,light+38);
            vertex(n.subtract(u).subtract(v),color);
            vertex(n.add(u).subtract(v),color);
            vertex(n.add(u).add(v),color);
            vertex(n.subtract(u).add(v),color);
        }
    }

    private static int rgb(int red, int green, int blue) {
        return 0xff000000 | (red<<16) | (green<<8) | blue;
    }

    private void vertex(Vec3 n, int color) {
        vertices.add(new Vertex((float)n.x*12,(float)n.y*12,(float)n.z*12,color));
    }

    private void sky(int i,int j) {
        double a = i*Math.PI/64, b = (j-32)*Math.PI/64;
        double x = Math.cos(a)*Math.cos(b), y = Math.sin(b), z = Math.sin(a)*Math.cos(b);
        // Evaluate in celestial coordinates, including across the seam
        // and the poles. A broad violet cloud and a thinner teal veil
        // share the same stationary frame as the stars.
        double d=y+0.52*x-0.33*z+0.16*Math.sin(4*x+3*z);
        double glow=(1+y)*0.5;
        double cloud=Math.exp(-6*d*d)*(0.65+0.35*Math.cos(4*z-2*x));
        double wisp=d+0.13*Math.cos(5*z+4*y)+0.04*Math.sin(10*x-8*z);
        double veil=Math.exp(-82*wisp*wisp)*(0.54+0.46*Math.cos(5*x+2*z));
        double violet=Math.exp(-12*(d-0.24)*(d-0.24))*(0.6+0.4*Math.cos(6*x-3*y));
        vertex(new Vec3(x,y,z),rgb((int)(12+12*glow+16*cloud+27*violet+6*veil),
                (int)(18+19*glow+20*cloud+8*violet+36*veil),
                (int)(39+33*glow+37*cloud+40*violet+32*veil)));
    }

    @Override public Vec3 getBrightnessDependentFogColor(Vec3 color,float daylight) { return color; }
    @Override public boolean isFoggyAt(int x,int z) { return false; }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partial, Matrix4f view, Camera camera,
                             Matrix4f projection, boolean foggy, Runnable setupFog) {
        setupFog.run();
        if (foggy || camera.getFluidInCamera()!=FogType.NONE) return true;
        if (camera.getEntity() instanceof LivingEntity e && (e.hasEffect(MobEffects.BLINDNESS)
                || e.hasEffect(MobEffects.DARKNESS))) return true;
        stars(SilkSurface.starSeed());
        var pose = SilkCamera.pose(camera.getPosition(),SilkSurface.phase(level,partial));
        Matrix4f matrix = new Matrix4f(view).rotate(SilkTransit.orientation(pose).conjugate());
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        try {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
            for (Vertex v : vertices) buffer.addVertex(matrix,v.x,v.y,v.z).setColor(v.rgb);
            BufferUploader.drawWithShader(buffer.buildOrThrow());
        } finally {
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
        }
        return true;
    }
}
