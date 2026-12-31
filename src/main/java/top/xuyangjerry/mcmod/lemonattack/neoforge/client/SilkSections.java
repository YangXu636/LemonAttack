package top.xuyangjerry.mcmod.lemonattack.neoforge.client;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import top.xuyangjerry.mcmod.lemonattack.neoforge.mixin.SilkViewAreaMixin;

/** A disconnected island has no path through the vanilla occlusion graph.
 * Reuse local buffers and allocate only nonempty sections outside the grid. */
public final class SilkSections {
    private final Long2ObjectOpenHashMap<RenderSection> extra=new Long2ObjectOpenHashMap<>();
    private final LongOpenHashSet retained=new LongOpenHashSet();
    private final List<RenderSection> active=new ArrayList<>();
    private long tick=Long.MIN_VALUE;
    private ChunkPos center;

    public void collect(ClientLevel level,ChunkPos pos,ViewArea area,SectionRenderDispatcher dispatcher,
                        List<RenderSection> output) {
        if (tick!=level.getGameTime() || !pos.equals(center)) {
            tick=level.getGameTime();
            center=pos;
            retained.clear();
            active.clear();
            var origin=new BlockPos.MutableBlockPos();
            for (var chunk : ((SilkChunks)level.getChunkSource()).lemonattack$loaded()) {
                int x=chunk.getPos().x, z=chunk.getPos().z;
                var sections=chunk.getSections();
                for (int i=0;i<sections.length;i++) {
                    if (sections[i].hasOnlyAir()) continue;
                    int y=i+level.getMinSection();
                    origin.set(x*16,y*16,z*16);
                    long key=SectionPos.asLong(x,y,z);
                    RenderSection section=extra.get(key);
                    // Keep the already compiled island across a chart switch.
                    // The vanilla grid is repositioned and initially uncompiled.
                    if (section==null) {
                        section=((SilkViewAreaMixin)area).lemonattack$sectionAt(origin);
                        if (section==null || !section.getOrigin().equals(origin)) {
                            section=dispatcher.new RenderSection(-1,x*16,y*16,z*16);
                            extra.put(key,section);
                        }
                    }
                    if (section.index==-1) retained.add(key);
                    active.add(section);
                }
            }
            var it=extra.long2ObjectEntrySet().fastIterator();
            while (it.hasNext()) {
                var e=it.next();
                if (retained.contains(e.getLongKey())) continue;
                e.getValue().releaseBuffers();
                it.remove();
            }
        }
        output.clear();
        output.addAll(active);
    }

    public boolean ready(ClientLevel level,BlockPos pos,ViewArea area) {
        var chunk=level.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
        if (chunk==null || level.isOutsideBuildHeight(pos)) return false;
        if (chunk.getSection(level.getSectionIndex(pos.getY())).hasOnlyAir()) return true;
        var section=extra.get(SectionPos.asLong(pos));
        if (section==null) section=((SilkViewAreaMixin)area).lemonattack$sectionAt(pos);
        return section!=null && SectionPos.asLong(section.getOrigin())==SectionPos.asLong(pos)
                && section.getCompiled()!=SectionRenderDispatcher.CompiledSection.UNCOMPILED;
    }

    public void dirty(int x,int y,int z,boolean immediate) {
        if (extra.isEmpty()) return;
        var section=extra.get(SectionPos.asLong(x,y,z));
        if (section!=null) section.setDirty(immediate);
    }

    public void clear() {
        for (var section : extra.values()) section.releaseBuffers();
        extra.clear();
        retained.clear();
        active.clear();
        center=null;
    }
}
