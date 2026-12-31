package top.xuyangjerry.mcmod.lemonattack.neoforge.world;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

// 记录“被酸味锻造过”的已放置方块，用于冒粒子
public class AcidForgedBlocks extends SavedData {
    public static final String DATA_NAME = "lemonattack_acid_forged_blocks";

    private final Set<BlockPos> positions = new HashSet<>();

    public static AcidForgedBlocks get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(AcidForgedBlocks::new, AcidForgedBlocks::load), DATA_NAME);
    }

    private static AcidForgedBlocks load(CompoundTag tag, HolderLookup.Provider registries) {
        AcidForgedBlocks data = new AcidForgedBlocks();
        for (long packed : tag.getLongArray("blocks")) {
            data.positions.add(BlockPos.of(packed));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray("blocks", this.positions.stream().mapToLong(BlockPos::asLong).toArray());
        return tag;
    }

    public void add(BlockPos pos) {
        if (this.positions.add(pos.immutable())) {
            this.setDirty();
        }
    }

    public void remove(BlockPos pos) {
        if (this.positions.remove(pos)) {
            this.setDirty();
        }
    }

    public boolean contains(BlockPos pos) {
        return this.positions.contains(pos);
    }

    public Set<BlockPos> positions() {
        return this.positions;
    }
}
