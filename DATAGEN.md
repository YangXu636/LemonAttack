# 数据生成（datagen）工作流

所有配方、模型、blockstate、战利品表、语言、伤害类型与标签都由代码生成，**不要**再往 `src/main/resources` 里手写 JSON。

## 命令

在 `nfo/1.21.1/LemonAttack` 下：

```
gradlew runData
```

生成物输出到 `src/generated/resources`（已被 `build.gradle` 的 `sourceSets.main.resources` 包含，会随 jar 打包）。

## Provider 一览

| 内容 | 类 |
| --- | --- |
| 配方 + 解锁进度 | `datagen/ModRecipeProvider` |
| 方块模型 / blockstate | `datagen/ModBlockStateProvider` |
| 物品模型 | `datagen/ModItemModelProvider` |
| 方块战利品表 | `datagen/ModBlockLootTables`（在 `LemonAttackDataGenerator` 里用 `LootTableProvider` 注册） |
| 语言（en_us / zh_cn） | `datagen/ModLanguageProvider`（按 locale 前缀区分中英） |
| 数据包注册表（伤害类型等） | `datagen/ModDatapackEntries` + `ModDamageTypes.bootstrap` |
| 伤害类型标签 | `datagen/ModDamageTypeTagsProvider` |

入口：`datagen/LemonAttackDataGenerator`（监听 `GatherDataEvent`）。

## 新增物品 / 方块

1. 在 `registry/ModItems`、`registry/ModBlocks` 注册。
2. 语言：在 `ModLanguageProvider.addTranslations()` 里加 `item.lemonattack.<id>` / `block.lemonattack.<id>`。
3. 模型：物品在 `ModItemModelProvider` 加 `basicItem(...)`；方块在 `ModBlockStateProvider` 注册模型与 blockstate。
4. 方块战利品表：在 `ModBlockLootTables.generate()` 里 `add(block, ...)`，并把新方块加进 `getKnownBlocks()`。
5. 配方：在 `ModRecipeProvider.buildRecipes()` 里加 builder。
6. 执行 `gradlew runData`。

## 新增效果

`registry/ModEffects` 注册 + `ModLanguageProvider` 加 `effect.lemonattack.<id>`。

## 注意事项

- **不要在 `src/main/resources` 放同名 JSON**：会和 `src/generated/resources` 冲突，`processResources` 直接报 duplicate。
- 贴图仍是手放的：`src/main/resources/assets/lemonattack/textures/{item,block}/*.png`（当前为空白占位图）。
- 自定义伤害类型要走 `ModDatapackEntries` 的 `RegistrySetBuilder`，并让标签 provider 使用 `datapackEntries.getRegistryProvider()` 的 lookup，否则会报 `missing following references`。
- `src/generated/resources/.cache` 会被构建排除，不要手动编辑。
