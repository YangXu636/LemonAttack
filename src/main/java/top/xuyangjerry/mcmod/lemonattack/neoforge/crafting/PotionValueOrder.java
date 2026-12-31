package top.xuyangjerry.mcmod.lemonattack.neoforge.crafting;

import java.util.Comparator;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;

// 药水价值顺序：先比等级（低优先），同级再比时长（短优先）；没有药水信息的排最后。
// 配方书一键摆放时用它挑最便宜的一瓶。
public final class PotionValueOrder {
    public static final Comparator<ItemStack> LOW_TO_HIGH = Comparator.comparing(
            PotionValueOrder::mainEffect,
            Comparator.nullsLast(Comparator.comparingInt(MobEffectInstance::getAmplifier)
                    .thenComparingInt(MobEffectInstance::getDuration)));

    public static MobEffectInstance mainEffect(ItemStack stack) {
        PotionContents contents = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        Potion potion = contents.potion().map(Holder::value).orElse(null);
        if (potion == null || potion.getEffects().isEmpty()) {
            return null;
        }
        return potion.getEffects().get(0);
    }

    private PotionValueOrder() {
    }
}
