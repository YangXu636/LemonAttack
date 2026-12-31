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
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import top.xuyangjerry.mcmod.lemonattack.neoforge.crafting.ComponentIngredient;
import top.xuyangjerry.mcmod.lemonattack.neoforge.crafting.IngredientSpec;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModRecipes;

// 有序 + 带组件：pattern/key 与 vanilla shaped 相同，key 值支持 {item|items, components}。
// 额外支持 result.count 与 remaining（{"<pattern 字符>": "<item id>"}，合成后按格回填）。
public class ShapedComponentsRecipe extends ShapedRecipe {
    private final String group;
    private final CraftingBookCategory category;
    private final List<String> patternStrings;
    private final Map<Character, IngredientSpec> keySpecs;
    private final Map<Character, Item> remaining;
    private final ItemStack result;
    private final boolean showNotification;

    public ShapedComponentsRecipe(String group, CraftingBookCategory category, List<String> patternStrings,
            Map<Character, IngredientSpec> keySpecs, Map<Character, Item> remaining, ItemStack result,
            boolean showNotification) {
        super(group, category, ShapedRecipePattern.of(toIngredients(keySpecs), patternStrings), result, showNotification);
        this.group = group;
        this.category = category;
        this.patternStrings = List.copyOf(patternStrings);
        this.keySpecs = Map.copyOf(keySpecs);
        this.remaining = Map.copyOf(remaining);
        this.result = result.copy();
        this.showNotification = showNotification;
    }

    private static Map<Character, Ingredient> toIngredients(Map<Character, IngredientSpec> keySpecs) {
        Map<Character, Ingredient> map = new LinkedHashMap<>();
        keySpecs.forEach((ch, spec) -> map.put(ch, spec.toIngredient()));
        return map;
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
    public boolean showNotification() {
        return this.showNotification;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return this.result.copy();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return this.result.copy();
    }

    // remaining：找到匹配该字符材料的格子，合成后把那格换成指定物品（例如药水 -> 玻璃瓶）
    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> list = super.getRemainingItems(input);
        for (Map.Entry<Character, Item> entry : this.remaining.entrySet()) {
            IngredientSpec spec = this.keySpecs.get(entry.getKey());
            if (spec == null) {
                continue;
            }
            Ingredient target = spec.toIngredient();
            for (int i = 0; i < input.size(); i++) {
                if (target.test(input.getItem(i))) {
                    list.set(i, new ItemStack(entry.getValue()));
                }
            }
        }
        return list;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.SHAPED_COMPONENTS_SERIALIZER.get();
    }

    // 供配方书摆放读取布局（Mixin 用）
    public List<String> patternStrings() {
        return this.patternStrings;
    }

    public Map<Character, IngredientSpec> keySpecs() {
        return this.keySpecs;
    }

    // ---- 序列化 ----

    public static final MapCodec<ShapedComponentsRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.STRING.optionalFieldOf("group", "").forGetter(ShapedComponentsRecipe::getGroup),
            CraftingBookCategory.CODEC.optionalFieldOf("category", CraftingBookCategory.MISC)
                    .forGetter(ShapedComponentsRecipe::category),
            Codec.STRING.listOf().fieldOf("pattern").forGetter(recipe -> recipe.patternStrings),
            Codec.unboundedMap(Codec.STRING, IngredientSpec.CODEC.codec()).fieldOf("key")
                    .forGetter(recipe -> toStringKeys(recipe.keySpecs)),
            Codec.unboundedMap(Codec.STRING, BuiltInRegistries.ITEM.byNameCodec())
                    .optionalFieldOf("remaining", Map.of()).forGetter(recipe -> toStringKeys(recipe.remaining)),
            ItemStack.CODEC.fieldOf("result").forGetter(recipe -> recipe.result),
            Codec.BOOL.optionalFieldOf("show_notification", true).forGetter(ShapedComponentsRecipe::showNotification))
            .apply(instance, ShapedComponentsRecipe::create));

    private static ShapedComponentsRecipe create(String group, CraftingBookCategory category, List<String> pattern,
            Map<String, IngredientSpec> key, Map<String, Item> remaining, ItemStack result, boolean showNotification) {
        Map<Character, IngredientSpec> specs = new LinkedHashMap<>();
        key.forEach((k, v) -> {
            if (!k.isEmpty()) {
                specs.put(k.charAt(0), v);
            }
        });
        Map<Character, Item> rem = new LinkedHashMap<>();
        remaining.forEach((k, v) -> {
            if (!k.isEmpty()) {
                rem.put(k.charAt(0), v);
            }
        });
        return new ShapedComponentsRecipe(group, category, pattern, specs, rem, result, showNotification);
    }

    private static <V> Map<String, V> toStringKeys(Map<Character, V> map) {
        Map<String, V> out = new LinkedHashMap<>();
        map.forEach((ch, value) -> out.put(String.valueOf(ch), value));
        return out;
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, ShapedComponentsRecipe> STREAM_CODEC = StreamCodec.of(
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
