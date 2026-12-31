package top.xuyangjerry.mcmod.lemonattack.neoforge.recipe;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.Level;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModDataComponents;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModDataComponents;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModItems;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModRecipes;

// 酸味锻造：template 槽空、addition 槽放强酸柠檬、base 槽放任意物品。
// 结果 = base 的副本 + acid_forged 组件 + 附魔光效覆盖，因此原版升级/纹饰配方仍可共存使用。
public class AcidSmithingRecipe implements SmithingRecipe {
    public static final AcidSmithingRecipe INSTANCE = new AcidSmithingRecipe();
    public static final MapCodec<AcidSmithingRecipe> CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, AcidSmithingRecipe> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public boolean matches(SmithingRecipeInput input, Level level) {
        return this.isTemplateIngredient(input.template())
                && this.isBaseIngredient(input.base())
                && this.isAdditionIngredient(input.addition());
    }

    // 强酸柠檬作为「锻造模板」放在 template 槽
    @Override
    public boolean isTemplateIngredient(ItemStack stack) {
        return stack.is(ModItems.STRONG_SOUR_LEMON.get());
    }

    // 底材料：任意非空物品（强酸柠檬自己也可以被锻造）；已带酸味锻造的物品不再重复锻造
    @Override
    public boolean isBaseIngredient(ItemStack stack) {
        return !stack.isEmpty() && !stack.has(ModDataComponents.ACID_FORGED.get());
    }

    // 附加槽留空
    @Override
    public boolean isAdditionIngredient(ItemStack stack) {
        return stack.isEmpty();
    }

    @Override
    public ItemStack assemble(SmithingRecipeInput input, HolderLookup.Provider registries) {
        ItemStack result = input.base().copy();
        result.setCount(1);
        result.set(ModDataComponents.ACID_FORGED.get(), true);
        // 没有附魔也显示光效；具体金色由客户端渲染替换
        result.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return result;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        // 结果取决于 base，没有固定产物
        return ItemStack.EMPTY;
    }

    // 不进配方书
    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.ACID_SMITHING_SERIALIZER.get();
    }
}
