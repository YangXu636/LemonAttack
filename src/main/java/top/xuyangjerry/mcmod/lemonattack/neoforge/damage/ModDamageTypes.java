package top.xuyangjerry.mcmod.lemonattack.neoforge.damage;

import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageScaling;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.Level;
import top.xuyangjerry.mcmod.lemonattack.neoforge.LemonAttack;

public class ModDamageTypes {
    public static final ResourceKey<DamageType> SOUR = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(LemonAttack.MODID, "sour"));

    public static DamageSource sour(Level level) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(SOUR));
    }

    // 数据生成用：把 sour 伤害类型注册进数据包
    public static void bootstrap(BootstrapContext<DamageType> context) {
        context.register(SOUR, new DamageType("sour", DamageScaling.NEVER, 0.0F));
    }
}
