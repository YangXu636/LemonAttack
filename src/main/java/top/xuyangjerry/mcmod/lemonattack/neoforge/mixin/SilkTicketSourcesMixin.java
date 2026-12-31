package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ChunkTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkTracking;

@Mixin(targets="net.minecraft.server.level.DistanceManager$FixedPlayerDistanceChunkTracker")
abstract class SilkTicketSourcesMixin extends ChunkTracker implements SilkTracking.Sources {
    @Unique private final Long2IntOpenHashMap lemonattack$users=new Long2IntOpenHashMap();
    @Unique private int lemonattack$range;
    @Unique private final Set<SilkTracking> lemonattack$views=new HashSet<>();

    @Override public void lemonattack$view(SilkTracking view,boolean add) {
        if (add) lemonattack$views.add(view);
        else lemonattack$views.remove(view);
    }

    @Override public int lemonattack$priority(long key,int vanilla) {
        if (!lemonattack$users.containsKey(key)) return vanilla;
        for (var view:lemonattack$views) vanilla=view.priority(key,vanilla);
        return vanilla;
    }

    protected SilkTicketSourcesMixin(int levels,int width,int height) {
        super(levels,width,height);
    }

    @Override public void lemonattack$range(int distance) {
        if (distance==lemonattack$range) return;
        boolean decrease=distance<lemonattack$range;
        lemonattack$range=distance;
        for (var it=lemonattack$users.keySet().iterator();it.hasNext();) {
            long key=it.nextLong();
            update(key,getLevelFromSource(key),decrease);
        }
    }

    @Override public void lemonattack$source(long key,boolean add) {
        if (add) {
            if (lemonattack$users.addTo(key,1)==0) update(key,lemonattack$range,true);
        } else if (lemonattack$users.containsKey(key) && lemonattack$users.addTo(key,-1)==1) {
            lemonattack$users.remove(key);
            update(key,getLevelFromSource(key),false);
        }
    }

    // A virtual source at the outermost level contributes just its own
    // chunk. Real players still have level zero and propagate normally.
    @Inject(method="getLevelFromSource",at=@At("RETURN"),cancellable=true)
    private void lemonattack$level(long pos,CallbackInfoReturnable<Integer> ci) {
        if (!lemonattack$users.isEmpty() && ci.getReturnValueI()>0 && lemonattack$users.containsKey(pos))
            ci.setReturnValue(lemonattack$range);
    }
}
