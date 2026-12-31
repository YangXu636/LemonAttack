package top.xuyangjerry.mcmod.lemonattack.neoforge.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import top.xuyangjerry.mcmod.lemonattack.neoforge.LemonAttack;

public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, LemonAttack.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> LEMON_TAB = CREATIVE_MODE_TABS.register("lemonattack",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.lemonattack"))
                    .withTabsBefore(CreativeModeTabs.COMBAT)
                    .icon(() -> ModItems.LEMON.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.LEMON.get());
                        output.accept(ModItems.LEMONADE.get());
                        output.accept(ModItems.STRONG_SOUR_LEMON.get());
                        // 酸药水：普通 / 延长 / 强化
                        output.accept(PotionContents.createItemStack(Items.POTION, ModPotions.SOUR));
                        output.accept(PotionContents.createItemStack(Items.POTION, ModPotions.LONG_SOUR));
                        output.accept(PotionContents.createItemStack(Items.POTION, ModPotions.STRONG_SOUR));
                    })
                    .build());
}
