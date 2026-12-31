package top.xuyangjerry.mcmod.lemonattack.neoforge.recipe;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import top.xuyangjerry.mcmod.lemonattack.neoforge.crafting.IngredientSpec;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModRecipes;

// 无序 + 带组件：ingredients 数组，元素格式与 shaped_components 的 key 值相同。
// 额外支持 result.count 与 remaining（{"<item id>": "<item id>"}，匹配到的格子合成后回填）。
public class ShapelessComponentsRecipe extends ShapelessRecipe {
    private final String group;
    private final CraftingBookCategory category;
    private final List<IngredientSpec> specs;
    private final Map<Item, Item> remaining;
    private final ItemStack result;
    private final boolean showNotification;

    public ShapelessComponentsRecipe(String group, CraftingBookCategory category, List<IngredientSpec> specs,
            Map<Item, Item> remaining, ItemStack result, boolean showNotification) {
        super(group, category, result, toIngredients(specs));
        this.group = group;
        this.category = category;
        this.specs = List.copyOf(specs);
        this.remaining = Map.copyOf(remaining);
        this.result = result.copy();
        this.showNotification = showNotification;
    }

    private static NonNullList<Ingredient> toIngredients(List<IngredientSpec> specs) {
        NonNullList<Ingredient> list = NonNullList.create();
        specs.forEach(spec -> list.add(spec.toIngredient()));
        return list;
    }

    @Override
    public String getGroup() {
        return this.group;
    }

    @Override
    public CraftingBookCategory category() {
        return this.category;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return this.result.copy();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return this.result.copy();
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> list = super.getRemainingItems(input);
        for (Map.Entry<Item, Item> entry : this.remaining.entrySet()) {
            for (int i = 0; i < input.size(); i++) {
                if (input.getItem(i).is(entry.getKey())) {
                    list.set(i, new ItemStack(entry.getValue()));
                }
            }
        }
        return list;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.SHAPELESS_COMPONENTS_SERIALIZER.get();
    }

    public boolean showNotification() {
        return this.showNotification;
    }

    // ---- 序列化 ----

    public static final MapCodec<ShapelessComponentsRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.STRING.optionalFieldOf("group", "").forGetter(ShapelessComponentsRecipe::getGroup),
            CraftingBookCategory.CODEC.optionalFieldOf("category", CraftingBookCategory.MISC)
                    .forGetter(ShapelessComponentsRecipe::category),
            IngredientSpec.CODEC.codec().listOf().fieldOf("ingredients")
                    .forGetter(recipe -> recipe.specs),
            Codec.unboundedMap(BuiltInRegistries.ITEM.byNameCodec(), BuiltInRegistries.ITEM.byNameCodec())
                    .optionalFieldOf("remaining", Map.of()).forGetter(recipe -> recipe.remaining),
            ItemStack.CODEC.fieldOf("result").forGetter(recipe -> recipe.result),
            Codec.BOOL.optionalFieldOf("show_notification", true).forGetter(ShapelessComponentsRecipe::showNotification))
            .apply(instance, ShapelessComponentsRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ShapelessComponentsRecipe> STREAM_CODEC = StreamCodec.of(
            (buf, recipe) -> {
                RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, buf.registryAccess());
                CompoundTag tag = (CompoundTag) CODEC.codec().encodeStart(ops, recipe).getOrThrow();
                buf.writeNbt(tag);
            },
            buf -> {
                RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, buf.registryAccess());
                CompoundTag tag = buf.readNbt();
                return CODEC.codec().parse(ops, tag).getOrThrow();
            });
}
