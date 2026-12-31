package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;

public final class SilkPlacement {
    private SilkPlacement() {}

    public static boolean denied(Level level,Player player) {
        return player!=null && !player.isCreative() && SilkSurface.active(level);
    }

    // Catch placements by tools or mod items that bypass BlockItem.place.
    // NeoForge also records ordinary property changes and tool use here.
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof Player p) || !denied(p.level(),p)) return;
        if (event instanceof BlockEvent.EntityMultiPlaceEvent multi
                ? multi.getReplacedBlockSnapshots().stream().anyMatch(SilkPlacement::addedBlock)
                : addedBlock(event.getBlockSnapshot())) event.setCanceled(true);
    }

    private static boolean addedBlock(BlockSnapshot snapshot) {
        var before=snapshot.getState();
        var after=snapshot.getCurrentState();
        return before.canBeReplaced() && !after.isAir() && !after.is(before.getBlock());
    }
}
