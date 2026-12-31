package top.xuyangjerry.mcmod.lemonattack.neoforge.datagen;

import java.util.concurrent.CompletableFuture;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageType;
import top.xuyangjerry.mcmod.lemonattack.neoforge.damage.ModDamageTypes;

// NeoForge 21.1 没有公开的 DamageTypeTagsProvider 基类，直接继承 vanilla TagsProvider<DamageType>
public class ModDamageTypeTagsProvider extends TagsProvider<DamageType> {
    public ModDamageTypeTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, Registries.DAMAGE_TYPE, lookupProvider);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        // 酸的额外伤害是魔法伤害：无视护甲
        tag(DamageTypeTags.BYPASSES_ARMOR).add(ModDamageTypes.SOUR);
    }
}
