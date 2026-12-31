package top.xuyangjerry.mcmod.lemonattack.neoforge;

import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkPaths;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkSurface;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkPose;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkPlacement;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkFolds;
import top.xuyangjerry.mcmod.lemonattack.neoforge.world.SilkLocate;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import top.xuyangjerry.mcmod.lemonattack.neoforge.brewing.ModBrewingRecipes;
import top.xuyangjerry.mcmod.lemonattack.neoforge.event.AcidForgedBlockEvents;
import top.xuyangjerry.mcmod.lemonattack.neoforge.event.AcidForgedEvents;
import top.xuyangjerry.mcmod.lemonattack.neoforge.event.ModEvents;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModBlocks;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModCreativeTabs;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModDataComponents;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModEffects;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModIngredients;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModItems;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModPotions;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModRecipes;

@Mod(LemonAttack.MODID)
public class LemonAttack {
    // Define mod id in a common place for everything to reference
    public static final String MODID = "lemonattack";
    // Directly reference a slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();

    public LemonAttack(IEventBus modEventBus, ModContainer modContainer) {
        SilkPaths.TYPES.register(modEventBus);
        modEventBus.addListener(SilkPose::register);
        NeoForge.EVENT_BUS.addListener(SilkSurface::load);
        NeoForge.EVENT_BUS.addListener(SilkPose::login);
        NeoForge.EVENT_BUS.addListener(SilkPlacement::onPlace);
        NeoForge.EVENT_BUS.addListener(SilkFolds::tick);
        NeoForge.EVENT_BUS.addListener(SilkFolds::serverTick);
        NeoForge.EVENT_BUS.addListener(SilkLocate::register);
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModEffects.MOB_EFFECTS.register(modEventBus);
        ModPotions.POTIONS.register(modEventBus);
        ModRecipes.RECIPE_SERIALIZERS.register(modEventBus);
        ModIngredients.INGREDIENT_TYPES.register(modEventBus);
        ModDataComponents.DATA_COMPONENT_TYPES.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);

        // Register our mod's ModConfigSpec so that FML can create and load the config file for us
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);

        // 酸效果：每次受伤额外受到魔法伤害
        NeoForge.EVENT_BUS.addListener(ModEvents::onIncomingDamage);
        // 酸味锻造：食用给抗性、炼药锅洗去
        NeoForge.EVENT_BUS.addListener(AcidForgedEvents::onItemUseFinish);
        NeoForge.EVENT_BUS.addListener(AcidForgedEvents::onRightClickBlock);
        // 酸味锻造方块：记录 / 清除 / 冒粒子
        NeoForge.EVENT_BUS.addListener(AcidForgedBlockEvents::onBlockPlaced);
        NeoForge.EVENT_BUS.addListener(AcidForgedBlockEvents::onBlockBroken);
        NeoForge.EVENT_BUS.addListener(AcidForgedBlockEvents::onServerTick);
        // 酿造：酸药水系列与柠檬水
        NeoForge.EVENT_BUS.addListener(ModBrewingRecipes::register);
    }
}
