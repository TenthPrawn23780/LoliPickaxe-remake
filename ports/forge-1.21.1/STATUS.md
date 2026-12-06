# Forge 1.21.1 移植状态

## 已完成
- 工程骨架：`gradle.properties`、`mods.toml`、`README.md`
- **128 个共享源码**已复制到 src/main/java（combat 11、core 3、mixin 20、network 34、storage 6、api 16 等）
- **DataComponents 迁移**：`nbt-to-components.py` 已跑，13 个文件的 NBT 入口替换为 `ItemDataHolder`
  - 已修正 `ItemDataHolder` 递归 bug
  - 已修正 `LoliPickaxeLevels` 读-改-写回写语义
  - `ItemDataHolder` 默认实现已换成 `DataComponents.CUSTOM_DATA`

## 待完成（按优先级）
1. **registry 层**（7 个文件）：`DeferredRegister` 从 `ForgeRegistries` 改为 `Registries`，
   `Enchantment`/`MobEffect`/`Attribute` 改成 `Holder<>`，`Item.Properties` 组件化。
2. **event 层**（43 个处理器）：Forge 1.21.1 事件包名变化不大，主要是 API 签名调整
   （`LivingHurtEvent` 等仍可用），可从主工程 event/ 复制后机械修正。
3. **item 层**：`PickaxeItem`/`TieredItem` 在 1.21 被移除，需改继承 `Item` + 自定义属性。
4. **client 层**：`RenderLevelStageEvent`、`Screen` API 微调。
5. **link 层**：`StorageLinkBlockEntity` 的 ForgeCapabilities → DataComponents/NeoForge Capabilities。
6. **build.gradle**：需新建（ForgeGradle 6 / Java 21）。

## 强度保证
`combat/` 与 `core/` 已是主工程最新代码（虚拟引擎、绝对攻击、伤害储存、防御核心），
移植时不会改动这些文件的算法，只做 1.21 API 适配，确保攻击/防御强度不变。
