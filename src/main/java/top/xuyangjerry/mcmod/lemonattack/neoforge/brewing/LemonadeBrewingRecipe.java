package top.xuyangjerry.mcmod.lemonattack.neoforge.brewing;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.neoforge.common.brewing.IBrewingRecipe;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModItems;

// 水瓶 + 柠檬 -> 柠檬水。只匹配"水瓶"，普通药水不受影响
public class LemonadeBrewingRecipe implements IBrewingRecipe {
    @Override
    public boolean isInput(ItemStack input) {
        return input.is(Items.POTION)
                && input.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER);
    }

    @Override
    public boolean isIngredient(ItemStack ingredient) {
        return ingredient.is(ModItems.LEMON.get());
    }

    @Override
    public ItemStack getOutput(ItemStack input, ItemStack ingredient) {
        if (isInput(input) && isIngredient(ingredient)) {
            return new ItemStack(ModItems.LEMONADE.get());
        }
        return ItemStack.EMPTY;
    }
}
