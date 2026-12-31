package top.xuyangjerry.mcmod.lemonattack.neoforge.registry;

import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import top.xuyangjerry.mcmod.lemonattack.neoforge.LemonAttack;
import top.xuyangjerry.mcmod.lemonattack.neoforge.crafting.ComponentIngredient;

public class ModIngredients {
    public static final DeferredRegister<IngredientType<?>> INGREDIENT_TYPES = DeferredRegister
            .create(NeoForgeRegistries.Keys.INGREDIENT_TYPES, LemonAttack.MODID);

    // 通用「带数据组件」配料
    public static final DeferredHolder<IngredientType<?>, IngredientType<ComponentIngredient>> COMPONENTS = INGREDIENT_TYPES
            .register("components",
                    () -> new IngredientType<>(ComponentIngredient.CODEC, ComponentIngredient.STREAM_CODEC));
}
