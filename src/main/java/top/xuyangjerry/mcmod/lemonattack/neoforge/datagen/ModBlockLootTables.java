package top.xuyangjerry.mcmod.lemonattack.neoforge.datagen;

import java.util.List;
import java.util.Set;

import net.minecraft.advancements.critereon.StatePropertiesPredicate;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition;
import net.minecraft.world.level.storage.loot.predicates.InvertedLootItemCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import top.xuyangjerry.mcmod.lemonattack.neoforge.block.LemonCropBlock;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModBlocks;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModItems;

public class ModBlockLootTables extends BlockLootSubProvider {
    private final Holder<Enchantment> fortune;

    protected ModBlockLootTables(HolderLookup.Provider registries) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
        this.fortune = registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE);
    }

    @Override
    protected void generate() {
        Block crop = ModBlocks.LEMON_CROP.get();
        Item lemon = ModItems.LEMON.get();

        var isMature = LootItemBlockStatePropertyCondition.hasBlockStateProperties(crop)
                .setProperties(StatePropertiesPredicate.Builder.properties()
                        .hasProperty(LemonCropBlock.AGE, 7));

        // 成熟：1-4 个柠檬，受时运影响
        // 未成熟：1 个柠檬
        LootTable.Builder table = LootTable.lootTable()
                .withPool(LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(lemon)
                                .apply(SetItemCountFunction.setCount(UniformGenerator.between(1, 4)))
                                .apply(ApplyBonusCount.addUniformBonusCount(fortune)))
                        .when(isMature))
                .withPool(LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1))
                        .add(LootItem.lootTableItem(lemon))
                        .when(InvertedLootItemCondition.invert(isMature)));

        add(crop, applyExplosionDecay(crop, table));
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return List.of(ModBlocks.LEMON_CROP.get());
    }
}
