package top.xuyangjerry.mcmod.lemonattack.neoforge.client;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModDataComponents;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModItems;

// 物品 tooltip 里加一行灰色「酸味锻造」；强酸柠檬自身额外标明它是锻造模板
public final class AcidForgedTooltip {
    public static void onItemTooltip(ItemTooltipEvent event) {
        if (event.getItemStack().is(ModItems.STRONG_SOUR_LEMON.get())) {
            event.getToolTip().add(1, Component.translatable("tooltip.lemonattack.smithing_template")
                    .withStyle(ChatFormatting.GRAY));
        }
        if (event.getItemStack().has(ModDataComponents.ACID_FORGED.get())) {
            event.getToolTip().add(Component.translatable("tooltip.lemonattack.acid_forged")
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    private AcidForgedTooltip() {
    }
}
