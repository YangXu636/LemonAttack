package top.xuyangjerry.mcmod.lemonattack.neoforge.registry;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import top.xuyangjerry.mcmod.lemonattack.neoforge.LemonAttack;
import top.xuyangjerry.mcmod.lemonattack.neoforge.block.LemonCropBlock;

public class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LemonAttack.MODID);

    // 柠檬作物：8 个生长阶段，和土豆一样
    public static final DeferredBlock<LemonCropBlock> LEMON_CROP = BLOCKS.register("lemon_crop",
            () -> new LemonCropBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PLANT)
                    .noCollission()
                    .randomTicks()
                    .instabreak()
                    .sound(SoundType.CROP)
                    .pushReaction(PushReaction.DESTROY)));
}
