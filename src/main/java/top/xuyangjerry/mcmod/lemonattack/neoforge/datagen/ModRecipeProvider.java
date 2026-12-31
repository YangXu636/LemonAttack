package top.xuyangjerry.mcmod.lemonattack.neoforge.datagen;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.AdvancementRewards;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.core.HolderSet;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.registries.DeferredHolder;
import top.xuyangjerry.mcmod.lemonattack.neoforge.LemonAttack;
import top.xuyangjerry.mcmod.lemonattack.neoforge.crafting.ComponentIngredient.ComponentSpec;
import top.xuyangjerry.mcmod.lemonattack.neoforge.crafting.IngredientSpec;
import top.xuyangjerry.mcmod.lemonattack.neoforge.recipe.AcidSmithingRecipe;
import top.xuyangjerry.mcmod.lemonattack.neoforge.recipe.ShapedComponentsRecipe;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModItems;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModPotions;

public class ModRecipeProvider extends RecipeProvider {
    // minecraft:recipes/root 的 AdvancementHolder：parent(AdvancementHolder) 是未弃用的重载
    private static final AdvancementHolder RECIPE_ROOT = new AdvancementHolder(
            ResourceLocation.withDefaultNamespace("recipes/root"),
            new Advancement(Optional.empty(), Optional.empty(), AdvancementRewards.EMPTY, Map.of(),
                    AdvancementRequirements.EMPTY, false));

    public ModRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    protected void buildRecipes(RecipeOutput recipeOutput) {
        // 柠檬：
        // 金 泪 金
        // 粘 下 粘
        // 金 粘 金
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.LEMON.get())
                .pattern("GTG")
                .pattern("SNS")
                .pattern("GSG")
                .define('G', Blocks.GOLD_BLOCK)
                .define('T', Items.GHAST_TEAR)
                .define('S', Blocks.SLIME_BLOCK)
                .define('N', Items.NETHER_STAR)
                .unlockedBy("has_nether_star", InventoryChangeTrigger.TriggerInstance.hasItems(Items.NETHER_STAR))
                .save(recipeOutput, ResourceLocation.fromNamespaceAndPath(LemonAttack.MODID, "lemon"));

        // 强酸柠檬（有序 3x3，产出 3 个，酸药水格留空玻璃瓶）：
        //     水
        //  柠 钻 柠
        //     柠
        ResourceLocation strongSourLemonId = ResourceLocation.fromNamespaceAndPath(LemonAttack.MODID,
                "strong_sour_lemon");
        AdvancementHolder advancement = recipeOutput.advancement()
                .parent(RECIPE_ROOT)
                .addCriterion("has_lemon", InventoryChangeTrigger.TriggerInstance.hasItems(ModItems.LEMON.get()))
                .rewards(AdvancementRewards.Builder.recipe(strongSourLemonId))
                .requirements(AdvancementRequirements.Strategy.AND)
                .build(strongSourLemonId.withPrefix("recipes/misc/"));

        Map<Character, IngredientSpec> key = new LinkedHashMap<>();
        key.put('T', sourPotionSpec());
        key.put('L', simpleSpec(ModItems.LEMON.get()));
        key.put('D', simpleSpec(Items.DIAMOND));

        recipeOutput.accept(strongSourLemonId,
                new ShapedComponentsRecipe("", CraftingBookCategory.MISC,
                        List.of(" T ", "LDL", " L "),
                        key,
                        Map.of('T', Items.GLASS_BOTTLE),
                        new ItemStack(ModItems.STRONG_SOUR_LEMON.get(), 3),
                        true),
                advancement);

        // 酸味锻造：锻造台里 template 放强酸柠檬、base 放任意物品、附加槽留空
        recipeOutput.accept(ResourceLocation.fromNamespaceAndPath(LemonAttack.MODID, "acid_smithing"),
                AcidSmithingRecipe.INSTANCE, null);
    }

    private static IngredientSpec simpleSpec(Item item) {
        return new IngredientSpec(Optional.of(item.builtInRegistryHolder()), Optional.empty(), ComponentSpec.EMPTY);
    }

    // 任一酸药水（普通 30s / 延长 90s / 强化 II）——三种变体是「或」关系
    private static IngredientSpec sourPotionSpec() {
        HolderSet<Item> potions = HolderSet.direct(Items.POTION.builtInRegistryHolder());
        List<DataComponentPatch> variants = List.of(
                potionPatch(ModPotions.SOUR),
                potionPatch(ModPotions.LONG_SOUR),
                potionPatch(ModPotions.STRONG_SOUR));
        return new IngredientSpec(Optional.empty(), Optional.of(potions),
                new ComponentSpec(variants, List.of(), List.of()));
    }

    private static DataComponentPatch potionPatch(DeferredHolder<Potion, Potion> potion) {
        return DataComponentPatch.builder()
                .set(DataComponents.POTION_CONTENTS, new PotionContents(potion))
                .build();
    }
}
