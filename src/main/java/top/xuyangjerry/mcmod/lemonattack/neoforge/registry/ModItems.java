package top.xuyangjerry.mcmod.lemonattack.neoforge.registry;

import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import top.xuyangjerry.mcmod.lemonattack.neoforge.LemonAttack;
import top.xuyangjerry.mcmod.lemonattack.neoforge.item.LemonItem;
import top.xuyangjerry.mcmod.lemonattack.neoforge.item.LemonadeItem;
import top.xuyangjerry.mcmod.lemonattack.neoforge.item.StrongSourLemonItem;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LemonAttack.MODID);

    // 柠檬：可食用（2 饥饿度 / 1 饱食度），也可像土豆一样种植
    public static final DeferredItem<LemonItem> LEMON = ITEMS.registerItem(
            "lemon",
            properties -> new LemonItem(properties.food(new FoodProperties.Builder()
                    .nutrition(2)
                    .saturationModifier(0.25F)
                    .build())),
            new Item.Properties());

    // 柠檬水：1 饥饿度 / 5 饱食度，堆叠 16，喝下返还玻璃瓶（alwaysEdible 忽略饱食度）
    public static final DeferredItem<LemonadeItem> LEMONADE = ITEMS.registerItem(
            "lemonade",
            properties -> new LemonadeItem(properties
                    .stacksTo(16)
                    .food(new FoodProperties.Builder()
                            .nutrition(1)
                            .saturationModifier(2.5F)
                            .alwaysEdible()
                            .usingConvertsTo(Items.GLASS_BOTTLE)
                            .build())),
            new Item.Properties());

    // 强酸柠檬：2 饥饿度 / 4 饱食度，吃下给 10 秒酸 II；不可种植，主要作为材料
    public static final DeferredItem<StrongSourLemonItem> STRONG_SOUR_LEMON = ITEMS.registerItem(
            "strong_sour_lemon",
            properties -> new StrongSourLemonItem(properties.food(new FoodProperties.Builder()
                    .nutrition(2)
                    .saturationModifier(1.0F)
                    .build())),
            new Item.Properties());
}
