package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.RenderChunkRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface;

import java.util.List;

/** Bake the static displacement once per section. Keep positions relative to
 * the vanilla origin, so distant ribbons never pass absolute floats to GL. */
@Mixin(SectionCompiler.class)
abstract class SilkMeshMixin {
    @Inject(method="compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderChunkRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;",at=@At("RETURN"))
    private void lemonattack$weave(SectionPos section, RenderChunkRegion region, VertexSorting sorting,
                                  SectionBufferBuilderPack buffers, List<?> renderers,
                                  CallbackInfoReturnable<SectionCompiler.Results> ci) {
        if (!SilkSurface.active(((SilkRegionAccessor)region).lemonattack$level())) return;
        var origin=Vec3.atLowerCornerOf(section.origin());
        for (var mesh:ci.getReturnValue().renderedLayers.values()) {
            var bytes=mesh.vertexBuffer();
            var format=mesh.drawState().format();
            int offset=format.getOffset(VertexFormatElement.POSITION);
            if (offset<0) continue;
            for (int i=0;i<mesh.drawState().vertexCount();i++,offset+=format.getVertexSize()) {
                Vec3 point=origin.add(bytes.getFloat(offset),bytes.getFloat(offset+4),bytes.getFloat(offset+8));
                Vec3 mapped=SilkSurface.world(point,0).subtract(origin);
                bytes.putFloat(offset,(float)mapped.x);
                bytes.putFloat(offset+4,(float)mapped.y);
                bytes.putFloat(offset+8,(float)mapped.z);
            }
        }
    }
}
