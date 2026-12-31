package top.xuyangjerry.mcmod.lemonattack.neoforge.mixin;

import java.util.function.IntSupplier;
import net.minecraft.server.level.DistanceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkTracking;

/** Only change submission order, after vanilla has decided ticket membership.
 * Resolve the priority on the server thread, before the sorter runs async. */
@Mixin(DistanceManager.PlayerTicketTracker.class)
abstract class SilkTicketPriorityMixin {
    @ModifyArgs(method="onLevelChange(JIZZ)V",at=@At(value="INVOKE",
            target="Lnet/minecraft/server/level/ChunkTaskPriorityQueueSorter;message(Ljava/lang/Runnable;JLjava/util/function/IntSupplier;)Lnet/minecraft/server/level/ChunkTaskPriorityQueueSorter$Message;"))
    private void lemonattack$prioritize(Args args) {
        long key=args.get(1);
        IntSupplier original=args.get(2);
        int level=original.getAsInt();
        int priority=((SilkTracking.Sources)this).lemonattack$priority(key,level);
        if (priority<level) args.set(2,(IntSupplier)()->priority);
    }
}
