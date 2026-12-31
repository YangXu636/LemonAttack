package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.xuyangjerry.mcmod.lemonattack.neoforge.client.SilkSections;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface;

@Mixin(LevelRenderer.class)
abstract class SilkOcclusionMixin {
    @Shadow private ClientLevel level;
    @Shadow private ViewArea viewArea;
    @Shadow private SectionRenderDispatcher sectionRenderDispatcher;
    @Shadow @Final private ObjectArrayList<RenderSection> visibleSections;
    @Unique private final SilkSections lemonattack$sections=new SilkSections();

    @Inject(method="setupRender",at=@At("TAIL"))
    private void lemonattack$includeFolds(CallbackInfo ci) {
        if (!SilkSurface.active(level)) return;
        var player=Minecraft.getInstance().player;
        if (player!=null) lemonattack$sections.collect(level,player.chunkPosition(),viewArea,
                sectionRenderDispatcher,visibleSections);
    }

    // Vanilla checks this before rendering entities, including the local
    // player in third person. Air sections deliberately have no mesh here.
    @Inject(method="isSectionCompiled",at=@At("HEAD"),cancellable=true)
    private void lemonattack$entitySection(BlockPos pos,CallbackInfoReturnable<Boolean> ci) {
        if (SilkSurface.active(level)) ci.setReturnValue(lemonattack$sections.ready(level,pos,viewArea));
    }

    @Inject(method="setSectionDirty(IIIZ)V",at=@At("HEAD"))
    private void lemonattack$dirty(int x,int y,int z,boolean immediate,CallbackInfo ci) {
        lemonattack$sections.dirty(x,y,z,immediate);
    }

    @Inject(method="addRecentlyCompiledSection",at=@At("HEAD"),cancellable=true)
    private void lemonattack$skipGraph(RenderSection section,CallbackInfo ci) {
        // Extra sections have no index in the vanilla occlusion graph.
        if (section.index==-1 && SilkSurface.active(level)) ci.cancel();
    }

    @Inject(method={"allChanged","setLevel","close"},at=@At("HEAD"))
    private void lemonattack$release(CallbackInfo ci) {
        lemonattack$sections.clear();
    }
}
