package top.xuyangjerry.mcmod.lemonattack.neoforge.crafting;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.ICustomIngredient;
import net.neoforged.neoforge.common.crafting.IngredientType;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModIngredients;

// 通用「带数据组件」配料：
//   {"type":"lemonattack:components",
//    "items": "minecraft:potion",
//    "components": { "contains": [ {...} ], "not_contains": [ {...} ], "exact": [ {...} ] }}
// contains / not_contains / exact 的每个元素都是候选，候选之间是「或」。
public class ComponentIngredient implements ICustomIngredient {

    // 组件判定模式：contains = 必须包含某个候选；not_contains = 不能匹配任何候选；exact = 组件补丁完全等于某个候选
    public record ComponentSpec(List<DataComponentPatch> contains, List<DataComponentPatch> notContains,
            List<DataComponentPatch> exact) {
        public static final ComponentSpec EMPTY = new ComponentSpec(List.of(), List.of(), List.of());

        public static final MapCodec<ComponentSpec> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                DataComponentPatch.CODEC.listOf().optionalFieldOf("contains", List.of()).forGetter(ComponentSpec::contains),
                DataComponentPatch.CODEC.listOf().optionalFieldOf("not_contains", List.of())
                        .forGetter(ComponentSpec::notContains),
                DataComponentPatch.CODEC.listOf().optionalFieldOf("exact", List.of()).forGetter(ComponentSpec::exact))
                .apply(instance, ComponentSpec::new));

        public boolean isEmpty() {
            return this.contains.isEmpty() && this.notContains.isEmpty() && this.exact.isEmpty();
        }
    }

    public static final MapCodec<ComponentIngredient> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            RegistryCodecs.homogeneousList(Registries.ITEM).fieldOf("items").forGetter(ComponentIngredient::items),
            ComponentSpec.CODEC.codec().optionalFieldOf("components", ComponentSpec.EMPTY)
                    .forGetter(ComponentIngredient::components))
            .apply(instance, ComponentIngredient::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ComponentIngredient> STREAM_CODEC = StreamCodec
            .composite(
                    ByteBufCodecs.holderSet(Registries.ITEM), ComponentIngredient::items,
                    DataComponentPatch.STREAM_CODEC.apply(ByteBufCodecs.list()),
                    ingredient -> ingredient.components().contains(),
                    DataComponentPatch.STREAM_CODEC.apply(ByteBufCodecs.list()),
                    ingredient -> ingredient.components().notContains(),
                    DataComponentPatch.STREAM_CODEC.apply(ByteBufCodecs.list()),
                    ingredient -> ingredient.components().exact(),
                    (items, contains, notContains, exact) -> new ComponentIngredient(items,
                            new ComponentSpec(contains, notContains, exact)));

    private final HolderSet<Item> items;
    private final ComponentSpec components;

    public ComponentIngredient(HolderSet<Item> items, ComponentSpec components) {
        this.items = items;
        this.components = components;
    }

    public HolderSet<Item> items() {
        return this.items;
    }

    public ComponentSpec components() {
        return this.components;
    }

    @Override
    public boolean test(ItemStack stack) {
        if (!this.items.contains(stack.getItemHolder())) {
            return false;
        }
        // contains：至少要命中一个候选
        if (!this.components.contains().isEmpty()
                && this.components.contains().stream().noneMatch(patch -> matchesContains(stack, patch))) {
            return false;
        }
        // not_contains：任何一个候选都不允许命中
        if (!this.components.notContains().isEmpty()
                && this.components.notContains().stream().anyMatch(patch -> matchesContains(stack, patch))) {
            return false;
        }
        // exact：组件补丁必须与某个候选完全一致
        if (!this.components.exact().isEmpty()
                && this.components.exact().stream().noneMatch(patch -> matchesExact(stack, patch))) {
            return false;
        }
        return true;
    }

    private static boolean matchesContains(ItemStack stack, DataComponentPatch patch) {
        for (var entry : patch.entrySet()) {
            DataComponentType<?> type = entry.getKey();
            Optional<?> expected = entry.getValue();
            if (expected.isEmpty()) {
                // 声明为移除：stack 上必须没有该组件
                if (stack.has(type)) {
                    return false;
                }
            } else if (!expected.get().equals(getComponent(stack, type))) {
                return false;
            }
        }
        return true;
    }

    private static boolean matchesExact(ItemStack stack, DataComponentPatch patch) {
        return patch.equals(stack.getComponentsPatch());
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static Object getComponent(ItemStack stack, DataComponentType<?> type) {
        return stack.get((DataComponentType) type);
    }

    @Override
    public Stream<ItemStack> getItems() {
        // 用候选的组件补丁造出真实的示例物品，配方书与幽灵配方才能正确显示
        List<DataComponentPatch> samples = new ArrayList<>();
        samples.addAll(this.components.contains());
        samples.addAll(this.components.exact());
        Stream.Builder<ItemStack> builder = Stream.builder();
        for (Holder<Item> item : this.items) {
            if (samples.isEmpty()) {
                builder.add(new ItemStack(item));
            } else {
                for (DataComponentPatch patch : samples) {
                    ItemStack stack = new ItemStack(item);
                    stack.applyComponents(patch);
                    builder.add(stack);
                }
            }
        }
        return builder.build();
    }

    @Override
    public boolean isSimple() {
        return this.components.isEmpty();
    }

    @Override
    public IngredientType<?> getType() {
        return ModIngredients.COMPONENTS.get();
    }
}
