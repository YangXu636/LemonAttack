package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ViewArea.class)
public interface SilkViewAreaMixin {
    @Invoker("getRenderSectionAt")
    RenderSection lemonattack$sectionAt(BlockPos pos);
}
