package top.xuyangjerry.mcmod.lemonattack.neoforge.brewing;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModItems;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModPotions;

public class ModBrewingRecipes {
    public static void register(RegisterBrewingRecipesEvent event) {
        PotionBrewing.Builder builder = event.getBuilder();

        // 柠檬 + 粗制的药水 -> 酸药水（30 秒 I）
        builder.addMix(Potions.AWKWARD, ModItems.LEMON.get(), ModPotions.SOUR);

        // 红石延长至 90 秒，荧石升级到 II 级
        builder.addMix(ModPotions.SOUR, Items.REDSTONE, ModPotions.LONG_SOUR);
        builder.addMix(ModPotions.SOUR, Items.GLOWSTONE_DUST, ModPotions.STRONG_SOUR);

        // 发酵蛛眼 -> 抗性提升药水，时长与等级不变
        builder.addMix(ModPotions.SOUR, Items.FERMENTED_SPIDER_EYE, ModPotions.RESISTANCE);
        builder.addMix(ModPotions.LONG_SOUR, Items.FERMENTED_SPIDER_EYE, ModPotions.LONG_RESISTANCE);
        builder.addMix(ModPotions.STRONG_SOUR, Items.FERMENTED_SPIDER_EYE, ModPotions.STRONG_RESISTANCE);

        // 水瓶 + 柠檬 -> 柠檬水（普通物品，不是药水）
        builder.addRecipe(new LemonadeBrewingRecipe());
    }
}
