package top.xuyangjerry.mcmod.lemonattack.neoforge.datagen;

import net.minecraft.data.PackOutput;
import net.minecraft.server.packs.PackType;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import top.xuyangjerry.mcmod.lemonattack.neoforge.LemonAttack;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModItems;

public class ModItemModelProvider extends ItemModelProvider {
    private final ExistingFileHelper existingFileHelper;

    public ModItemModelProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, LemonAttack.MODID, existingFileHelper);
        this.existingFileHelper = existingFileHelper;
    }

    @Override
    protected void registerModels() {
        basicItem(ModItems.LEMON.get());
        basicItem(ModItems.LEMONADE.get());
        basicItem(ModItems.STRONG_SOUR_LEMON.get());
    }
}
