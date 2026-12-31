package top.xuyangjerry.mcmod.lemonattack.neoforge.datagen;

import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;

public class ModLanguageProvider extends LanguageProvider {
    private final boolean chinese;

    public ModLanguageProvider(PackOutput output, String modid, String locale) {
        super(output, modid, locale);
        this.chinese = locale.startsWith("zh");
    }

    @Override
    protected void addTranslations() {
        add("itemGroup.lemonattack", chinese ? "柠檬袭击" : "Lemon Attack");

        add("item.lemonattack.lemon", chinese ? "柠檬" : "Lemon");
        add("item.lemonattack.lemonade", chinese ? "柠檬水" : "Lemonade");
        add("item.lemonattack.strong_sour_lemon", chinese ? "强酸柠檬" : "Strong Sour Lemon");
        add("block.lemonattack.lemon_crop", chinese ? "柠檬作物" : "Lemon Crop");
        add("effect.lemonattack.sour", chinese ? "酸" : "Sour");
        add("effect.lemonattack.grimace", chinese ? "面容扭曲" : "Grimace");
        add("tooltip.lemonattack.acid_forged", chinese ? "酸味锻造" : "Acid Forged");
        add("tooltip.lemonattack.smithing_template", chinese ? "锻造模板" : "Smithing Template");
        add("death.attack.sour", chinese ? "%1$s 被酸溶解了" : "%1$s was dissolved by acid");
        add("death.attack.sour.player", chinese ? "%1$s 在与 %2$s 战斗时被酸溶解了" : "%1$s was dissolved by acid while fighting %2$s");

        // 配置界面
        add("lemonattack.configuration.title", chinese ? "柠檬袭击 配置" : "LemonAttack Configs");
        add("lemonattack.configuration.section.lemonattack.common.toml", chinese ? "柠檬袭击 配置" : "LemonAttack Configs");
        add("lemonattack.configuration.section.lemonattack.common.toml.title", chinese ? "柠檬袭击 配置" : "LemonAttack Configs");
        add("lemonattack.configuration.items", chinese ? "物品列表" : "Item List");
        add("lemonattack.configuration.logDirtBlock", chinese ? "记录泥土方块" : "Log Dirt Block");
        add("lemonattack.configuration.magicNumberIntroduction", chinese ? "魔法数字文本" : "Magic Number Text");
        add("lemonattack.configuration.magicNumber", chinese ? "魔法数字" : "Magic Number");

        // 药水名称（含喷溅 / 滞留 / 药水箭变体）
        addPotionNames("sour", chinese ? "酸" : "Sour");
        addPotionNames("long_sour", chinese ? "酸" : "Sour");
        addPotionNames("strong_sour", chinese ? "酸" : "Sour");
        addPotionNames("resistance", chinese ? "抗性提升" : "Resistance");
        addPotionNames("long_resistance", chinese ? "抗性提升" : "Resistance");
        addPotionNames("strong_resistance", chinese ? "抗性提升" : "Resistance");
    }

    private void addPotionNames(String id, String name) {
        if (chinese) {
            add("item.minecraft.potion.effect." + id, name + "药水");
            add("item.minecraft.splash_potion.effect." + id, "喷溅型" + name + "药水");
            add("item.minecraft.lingering_potion.effect." + id, "滞留型" + name + "药水");
            add("item.minecraft.tipped_arrow.effect." + id, name + "之箭");
        } else {
            add("item.minecraft.potion.effect." + id, "Potion of " + name);
            add("item.minecraft.splash_potion.effect." + id, "Splash Potion of " + name);
            add("item.minecraft.lingering_potion.effect." + id, "Lingering Potion of " + name);
            add("item.minecraft.tipped_arrow.effect." + id, "Arrow of " + name);
        }
    }
}
