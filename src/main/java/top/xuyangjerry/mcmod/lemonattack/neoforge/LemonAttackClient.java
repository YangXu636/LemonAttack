package top.xuyangjerry.mcmod.lemonattack.neoforge;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import top.xuyangjerry.mcmod.lemonattack.neoforge.client.SilkSky;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import top.xuyangjerry.mcmod.lemonattack.neoforge.client.AcidForgedTooltip;
import top.xuyangjerry.mcmod.lemonattack.neoforge.client.AcidGlintRenderTypes;
import top.xuyangjerry.mcmod.lemonattack.neoforge.client.GrimaceClientEvents;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = LemonAttack.MODID, dist = Dist.CLIENT)
// You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
@EventBusSubscriber(modid = LemonAttack.MODID, value = Dist.CLIENT)
public class LemonAttackClient {
    public LemonAttackClient(ModContainer container) {
        // Allows NeoForge to create a config screen for this mod's configs.
        // The config screen is accessed by going to the Mods screen > clicking on your mod > clicking on config.
        // Do not forget to add translations for your config options to the en_us.json file.
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        // 面容扭曲：渲染时对头部顶点做变形，渲染完复原
        NeoForge.EVENT_BUS.addListener(GrimaceClientEvents::onRenderPre);
        NeoForge.EVENT_BUS.addListener(GrimaceClientEvents::onRenderPost);
        NeoForge.EVENT_BUS.addListener(GrimaceClientEvents::onEffectRemoved);
        NeoForge.EVENT_BUS.addListener(GrimaceClientEvents::onClientTick);
        // 酸味锻造：tooltip 灰色小字
        NeoForge.EVENT_BUS.addListener(AcidForgedTooltip::onItemTooltip);
    }

    @SubscribeEvent
    static void registerSilkSky(RegisterDimensionSpecialEffectsEvent event) {
        event.register(ResourceLocation.fromNamespaceAndPath(LemonAttack.MODID,"silk"),new SilkSky());
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        // Some client setup code
        LemonAttack.LOGGER.info("HELLO FROM CLIENT SETUP");
        LemonAttack.LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
    }

    // 把金色 glint 注册进 RenderBuffers 的固定批次，flush 顺序与原版 glint 一致，
    // 这样 EQUAL_DEPTH_TEST 才能和物品本体逐像素对齐（透明区域被深度测试裁掉，光效只贴在不透明像素上）
    @SubscribeEvent
    static void onRegisterRenderBuffers(RegisterRenderBuffersEvent event) {
        event.registerRenderBuffer(AcidGlintRenderTypes.ACID_GLINT);
        event.registerRenderBuffer(AcidGlintRenderTypes.ACID_ARMOR_GLINT);
    }
}
