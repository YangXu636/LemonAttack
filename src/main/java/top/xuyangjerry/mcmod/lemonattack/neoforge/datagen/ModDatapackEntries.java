package top.xuyangjerry.mcmod.lemonattack.neoforge.datagen;

import java.util.Set;
import java.util.concurrent.CompletableFuture;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import top.xuyangjerry.mcmod.lemonattack.neoforge.LemonAttack;
import top.xuyangjerry.mcmod.lemonattack.neoforge.damage.ModDamageTypes;

// 数据包内置注册表条目（伤害类型等）
public class ModDatapackEntries extends DatapackBuiltinEntriesProvider {
    private static final RegistrySetBuilder BUILDER = new RegistrySetBuilder()
            .add(Registries.DAMAGE_TYPE, ModDamageTypes::bootstrap);

    public ModDatapackEntries(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries, BUILDER, Set.of(LemonAttack.MODID));
    }
}
