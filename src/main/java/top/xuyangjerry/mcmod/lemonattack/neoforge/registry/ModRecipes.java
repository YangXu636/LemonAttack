package top.xuyangjerry.mcmod.lemonattack.neoforge.registry;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import top.xuyangjerry.mcmod.lemonattack.neoforge.LemonAttack;
import top.xuyangjerry.mcmod.lemonattack.neoforge.recipe.AcidSmithingRecipe;
import top.xuyangjerry.mcmod.lemonattack.neoforge.recipe.ShapedComponentsRecipe;
import top.xuyangjerry.mcmod.lemonattack.neoforge.recipe.ShapelessComponentsRecipe;

// 只注册 serializer：配方 JSON 的 "type" 用它；
// Recipe.getType() 保持原版 RecipeType.CRAFTING，否则 CraftingMenu 按 CRAFTING 索引时找不到这条配方
//（结果槽计算与 getRemainingItemsFor 都会失效）。
public class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, LemonAttack.MODID);

    // 酸味锻造（自定义 smithing 配方）
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<AcidSmithingRecipe>> ACID_SMITHING_SERIALIZER = RECIPE_SERIALIZERS
            .register("acid_smithing", () -> new RecipeSerializer<AcidSmithingRecipe>() {
                @Override
                public MapCodec<AcidSmithingRecipe> codec() {
                    return AcidSmithingRecipe.CODEC;
                }

                @Override
                public StreamCodec<RegistryFriendlyByteBuf, AcidSmithingRecipe> streamCodec() {
                    return AcidSmithingRecipe.STREAM_CODEC;
                }
            });

    // 有序 + 带组件
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ShapedComponentsRecipe>> SHAPED_COMPONENTS_SERIALIZER = RECIPE_SERIALIZERS
            .register("shaped_components", () -> new RecipeSerializer<ShapedComponentsRecipe>() {
                @Override
                public MapCodec<ShapedComponentsRecipe> codec() {
                    return ShapedComponentsRecipe.CODEC;
                }

                @Override
                public StreamCodec<RegistryFriendlyByteBuf, ShapedComponentsRecipe> streamCodec() {
                    return ShapedComponentsRecipe.STREAM_CODEC;
                }
            });

    // 无序 + 带组件
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ShapelessComponentsRecipe>> SHAPELESS_COMPONENTS_SERIALIZER = RECIPE_SERIALIZERS
            .register("shapeless_components", () -> new RecipeSerializer<ShapelessComponentsRecipe>() {
                @Override
                public MapCodec<ShapelessComponentsRecipe> codec() {
                    return ShapelessComponentsRecipe.CODEC;
                }

                @Override
                public StreamCodec<RegistryFriendlyByteBuf, ShapelessComponentsRecipe> streamCodec() {
                    return ShapelessComponentsRecipe.STREAM_CODEC;
                }
            });
}
