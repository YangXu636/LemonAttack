package top.xuyangjerry.mcmod.lemonattack.neoforge.registry;

import com.mojang.serialization.Codec;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import top.xuyangjerry.mcmod.lemonattack.neoforge.LemonAttack;

public class ModDataComponents {
    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENT_TYPES = DeferredRegister
            .create(Registries.DATA_COMPONENT_TYPE, LemonAttack.MODID);

    // 酸味锻造标记：存在即为 true（不写 false，省组件）
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> ACID_FORGED = DATA_COMPONENT_TYPES
            .register("acid_forged", () -> DataComponentType.<Boolean>builder()
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL)
                    .build());

    private ModDataComponents() {
    }
}
