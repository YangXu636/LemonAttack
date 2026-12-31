package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import it.unimi.dsi.fastutil.HashCommon;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.xuyangjerry.mcmod.lemonattack.neoforge.client.SilkChunks;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface;

/** Two separated islands cannot share the vanilla modulo-indexed grid.
 * Store only received chunks, retaining vanilla packet and unload hooks. */
@Mixin(ClientChunkCache.class)
abstract class SilkChunkCacheMixin implements SilkChunks {
    @Shadow @Final private ClientLevel level;
    @Shadow @Final private LevelChunk emptyChunk;
    @Unique private final ConcurrentHashMap<Long,LevelChunk> lemonattack$chunks=new ConcurrentHashMap<>();

    @Unique private static long lemonattack$key(int x,int z) {
        return HashCommon.mix(ChunkPos.asLong(x,z));
    }

    @Override public Iterable<LevelChunk> lemonattack$loaded() {
        return lemonattack$chunks.values();
    }

    @Inject(method="getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/LevelChunk;",
            at=@At("HEAD"),cancellable=true)
    private void lemonattack$get(int x,int z,ChunkStatus status,boolean required,CallbackInfoReturnable<LevelChunk> ci) {
        if (SilkSurface.active(level))
            ci.setReturnValue(lemonattack$chunks.getOrDefault(lemonattack$key(x,z),required ? emptyChunk : null));
    }

    @Inject(method="replaceWithPacketData",at=@At("HEAD"),cancellable=true)
    private void lemonattack$receive(int x,int z,FriendlyByteBuf buffer,CompoundTag tag,
            Consumer<ClientboundLevelChunkPacketData.BlockEntityTagOutput> consumer,CallbackInfoReturnable<LevelChunk> ci) {
        if (!SilkSurface.active(level)) return;
        long key=lemonattack$key(x,z);
        var chunk=lemonattack$chunks.get(key);
        if (chunk==null) chunk=new LevelChunk(level,new ChunkPos(x,z));
        chunk.replaceWithPacketData(buffer,tag,consumer);
        lemonattack$chunks.put(key,chunk);
        level.onChunkLoaded(chunk.getPos());
        NeoForge.EVENT_BUS.post(new ChunkEvent.Load(chunk,false));
        ci.setReturnValue(chunk);
    }

    @Inject(method="replaceBiomes",at=@At("HEAD"),cancellable=true)
    private void lemonattack$biomes(int x,int z,FriendlyByteBuf buffer,CallbackInfo ci) {
        if (!SilkSurface.active(level)) return;
        var chunk=lemonattack$chunks.get(lemonattack$key(x,z));
        if (chunk!=null) chunk.replaceBiomes(buffer);
        ci.cancel();
    }

    @Inject(method="drop",at=@At("HEAD"),cancellable=true)
    private void lemonattack$drop(ChunkPos pos,CallbackInfo ci) {
        if (!SilkSurface.active(level)) return;
        long key=lemonattack$key(pos.x,pos.z);
        var chunk=lemonattack$chunks.get(key);
        if (chunk!=null) {
            NeoForge.EVENT_BUS.post(new ChunkEvent.Unload(chunk));
            if (lemonattack$chunks.remove(key,chunk)) level.unload(chunk);
        }
        ci.cancel();
    }

    @Inject(method="getLoadedChunksCount",at=@At("HEAD"),cancellable=true)
    private void lemonattack$count(CallbackInfoReturnable<Integer> ci) {
        if (SilkSurface.active(level)) ci.setReturnValue(lemonattack$chunks.size());
    }
}
