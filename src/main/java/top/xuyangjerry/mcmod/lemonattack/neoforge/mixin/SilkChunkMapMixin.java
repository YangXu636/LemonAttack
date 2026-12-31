package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import net.minecraft.network.protocol.game.ClientboundSetChunkCacheCenterPacket;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkHolder;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ChunkTrackingView;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Unique;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkTracking;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkPose;
import net.minecraft.world.phys.Vec3;

@Mixin(ChunkMap.class)
abstract class SilkChunkMapMixin {
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private Long2ObjectLinkedOpenHashMap<ChunkHolder> pendingUnloads;
    @Shadow private int serverViewDistance;

    // A chart switch can immediately promote an unloading chunk back to
    // the live map. A stale retry would otherwise queue itself forever
    // while the revived holder has active generation references.
    @Inject(method="scheduleUnload",at=@At("HEAD"),cancellable=true)
    private void lemonattack$skipRevived(long key,ChunkHolder holder,CallbackInfo ci) {
        if (SilkSurface.active(level) && pendingUnloads.get(key)!=holder) ci.cancel();
    }

    @Shadow abstract int getPlayerViewDistance(ServerPlayer player);
    @Shadow private void markChunkPendingToSend(ServerPlayer player,ChunkPos pos) { throw new AssertionError(); }
    @Shadow private static void dropChunk(ServerPlayer player,ChunkPos pos) { throw new AssertionError(); }

    @Unique private SilkTracking.Sources lemonattack$sources() {
        return (SilkTracking.Sources)level.getChunkSource().chunkMap.getDistanceManager().playerTicketManager;
    }

    @Inject(method="updatePlayerStatus",at=@At("HEAD"))
    private void lemonattack$leave(ServerPlayer player,boolean track,CallbackInfo ci) {
        if (!track && SilkSurface.active(level))
            SilkTracking.change(lemonattack$sources(),player.getChunkTrackingView(),ChunkTrackingView.EMPTY);
    }

    @Inject(method="updateChunkTracking",at=@At("HEAD"),cancellable=true)
    private void lemonattack$trackFold(ServerPlayer player,CallbackInfo ci) {
        if (!SilkSurface.active(level)) return;
        ci.cancel();
        if (level!=player.level()) return;
        var center=player.chunkPosition();
        var sources=lemonattack$sources();
        sources.lemonattack$range(serverViewDistance);
        var proxy=player.getEyePosition();
        var pose=SilkPose.get(player);
        var eye=pose==null ? SilkSurface.world(proxy,SilkSurface.phase(level,0)) : pose.center();
        var down=pose!=null ? Vec3.ZERO : SilkTracking.descent(proxy,eye,level.getMinBuildHeight());
        int distance=getPlayerViewDistance(player);
        var old=player.getChunkTrackingView();
        if (old instanceof SilkTracking view && view.matches(center,distance,eye,down)) {
            return;
        }
        var next=new SilkTracking(center,distance,eye,down);
        // Vanilla's fallback for two non-rectangular views drops every
        // old chunk. Send just the difference and retain the real center.
        old.forEach(pos->{ if (!next.contains(pos)) dropChunk(player,pos); });
        player.connection.send(new ClientboundSetChunkCacheCenterPacket(center.x,center.z));
        player.setChunkTrackingView(next);
        SilkTracking.change(sources,old,next);
        next.forEach(pos->{ if (!old.contains(pos)) markChunkPendingToSend(player,pos); });
    }
}
