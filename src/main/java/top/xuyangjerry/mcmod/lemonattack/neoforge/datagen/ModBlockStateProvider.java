package top.xuyangjerry.mcmod.lemonattack.neoforge.datagen;

import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import top.xuyangjerry.mcmod.lemonattack.neoforge.LemonAttack;
import top.xuyangjerry.mcmod.lemonattack.neoforge.block.LemonCropBlock;
import top.xuyangjerry.mcmod.lemonattack.neoforge.registry.ModBlocks;

public class ModBlockStateProvider extends BlockStateProvider {
    private final ExistingFileHelper existingFileHelper;

    public ModBlockStateProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, LemonAttack.MODID, existingFileHelper);
        this.existingFileHelper = existingFileHelper;
    }

    @Override
    protected void registerStatesAndModels() {
        getVariantBuilder(ModBlocks.LEMON_CROP.get()).forAllStates(state -> {
            int age = state.getValue(LemonCropBlock.AGE);
            String name = "lemon_crop_stage" + age;
            ResourceLocation texture = modLoc("block/" + name);
            // 作物贴图暂时没有：标记为已生成以跳过存在性校验，游戏内会显示紫黑块
            existingFileHelper.trackGenerated(texture, PackType.CLIENT_RESOURCES, ".png", "textures");
            return ConfiguredModel.builder().modelFile(models().crop(name, texture)).build();
        });
    }
}
