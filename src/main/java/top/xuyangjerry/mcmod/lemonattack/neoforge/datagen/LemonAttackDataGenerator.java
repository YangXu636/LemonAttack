package top.xuyangjerry.mcmod.lemonattack.neoforge.datagen;

import java.util.List;
import java.util.Set;

import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import top.xuyangjerry.mcmod.lemonattack.neoforge.LemonAttack;

// 数据生成入口：gradlew runData 时触发，输出到 src/generated/resources
@EventBusSubscriber(modid = LemonAttack.MODID, bus = EventBusSubscriber.Bus.MOD)
public class LemonAttackDataGenerator {
    @SubscribeEvent
    public static void gatherData(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        PackOutput output = generator.getPackOutput();
        ExistingFileHelper existingFileHelper = event.getExistingFileHelper();

        if (event.includeClient()) {
            generator.addProvider(true, new ModLanguageProvider(output, LemonAttack.MODID, "en_us"));
            generator.addProvider(true, new ModLanguageProvider(output, LemonAttack.MODID, "zh_cn"));

            generator.addProvider(true, new ModBlockStateProvider(output, existingFileHelper));
            generator.addProvider(true, new ModItemModelProvider(output, existingFileHelper));
        }

        if (event.includeServer()) {
            generator.addProvider(true, new ModRecipeProvider(output, event.getLookupProvider()));
            generator.addProvider(true, new LootTableProvider(output, Set.of(), List.of(
                    new LootTableProvider.SubProviderEntry(ModBlockLootTables::new, LootContextParamSets.BLOCK)),
                    event.getLookupProvider()));

            DatapackBuiltinEntriesProvider datapackEntries = new ModDatapackEntries(output, event.getLookupProvider());
            generator.addProvider(true, datapackEntries);
            // 标签必须用包含新增伤害类型的 lookup，否则校验不到 lemonattack:sour
            generator.addProvider(true, new ModDamageTypeTagsProvider(output, datapackEntries.getRegistryProvider()));
        }
    }
}
