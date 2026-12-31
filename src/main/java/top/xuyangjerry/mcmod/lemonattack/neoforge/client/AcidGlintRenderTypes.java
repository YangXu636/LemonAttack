package top.xuyangjerry.mcmod.lemonattack.neoforge.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import top.xuyangjerry.mcmod.lemonattack.neoforge.LemonAttack;

// 金色附魔光效：用原版 glint 的 shader/透明/UV 滚动参数，只把贴图换成染色后的 acid_glint.png
public final class AcidGlintRenderTypes {
    private static final ResourceLocation ACID_GLINT_TEXTURE = ResourceLocation
            .fromNamespaceAndPath(LemonAttack.MODID, "textures/misc/acid_glint.png");
    private static final ResourceLocation ACID_ENTITY_GLINT_TEXTURE = ResourceLocation
            .fromNamespaceAndPath(LemonAttack.MODID, "textures/misc/acid_glint_entity.png");

    public static final RenderType ACID_GLINT = RenderType.create(
            "lemonattack_acid_glint",
            DefaultVertexFormat.POSITION_TEX,
            VertexFormat.Mode.QUADS,
            1536,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_GLINT_SHADER)
                    .setTextureState(new RenderStateShard.TextureStateShard(ACID_GLINT_TEXTURE, true, false))
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setDepthTestState(RenderStateShard.EQUAL_DEPTH_TEST)
                    .setTransparencyState(RenderStateShard.GLINT_TRANSPARENCY)
                    .setTexturingState(RenderStateShard.GLINT_TEXTURING)
                    .createCompositeState(false));

    // 盔甲专用：逐项照抄原版 RenderType.armorEntityGlint()，只把贴图换成金色实体光效贴图
    // （关键是 ENTITY_GLINT_TEXTURING + VIEW_OFFSET_Z_LAYERING，后者负责把光效层压向相机一侧，避免深度冲突）
    public static final RenderType ACID_ARMOR_GLINT = RenderType.create(
            "lemonattack_acid_armor_glint",
            DefaultVertexFormat.POSITION_TEX,
            VertexFormat.Mode.QUADS,
            1536,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_ARMOR_ENTITY_GLINT_SHADER)
                    .setTextureState(new RenderStateShard.TextureStateShard(ACID_ENTITY_GLINT_TEXTURE, true, false))
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setDepthTestState(RenderStateShard.EQUAL_DEPTH_TEST)
                    .setTransparencyState(RenderStateShard.GLINT_TRANSPARENCY)
                    .setTexturingState(RenderStateShard.ENTITY_GLINT_TEXTURING)
                    .setLayeringState(RenderStateShard.VIEW_OFFSET_Z_LAYERING)
                    .createCompositeState(false));

    private AcidGlintRenderTypes() {
    }
}
