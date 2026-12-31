package top.xuyangjerry.mcmod.lemonattack.neoforge.crafting;

import java.util.Optional;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;

// 配方 JSON 里单个材料的写法：
//   {"item": "minecraft:potion", "components": {"contains": [...]}}
//   {"items": ["a","b"]} / {"items": "#tag"}
public record IngredientSpec(Optional<Holder<Item>> item, Optional<HolderSet<Item>> items,
        ComponentIngredient.ComponentSpec components) {

    public static final MapCodec<IngredientSpec> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BuiltInRegistries.ITEM.holderByNameCodec().optionalFieldOf("item").forGetter(IngredientSpec::item),
            RegistryCodecs.homogeneousList(Registries.ITEM).optionalFieldOf("items").forGetter(IngredientSpec::items),
            ComponentIngredient.ComponentSpec.CODEC.codec()
                    .optionalFieldOf("components", ComponentIngredient.ComponentSpec.EMPTY)
                    .forGetter(IngredientSpec::components))
            .apply(instance, IngredientSpec::new));

    public Ingredient toIngredient() {
        HolderSet<Item> set = this.items.orElseGet(() -> this.item
                .map(HolderSet::direct)
                .orElseThrow(() -> new IllegalArgumentException("ingredient spec needs either 'item' or 'items'")));
        // 组件为空时 ComponentIngredient 就是普通的 item/tag 匹配（isSimple() == true）
        return new ComponentIngredient(set, this.components).toVanilla();
    }
}
