# Forge 1.21.1 移植状态

## 已完成（更新：177 个 Java 文件，类引用 0 真缺口）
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


## 最新进展（代理完成后）
- registry 7 个、event 16 个已由代理完成（逐条核对官方 1.21.1 API）
- 代理权限外的 27 个类已由主代理补齐：入口 LoliPickaxe、api/forge 全部实现、
  item/menu/link/sound/fluid/recipe 等
- 静态自检：177 个文件，0 个真实类缺口（剩余 4 项为枚举常量/内部类误报）
- **尚未做 1.21.1 的真实编译验证**（需把本工程加入 CI 或本地 Gradle）

## 网络层待办（重要）
Forge 1.21.1 完全重写了网络 API：
- 1.20.1：`SimpleChannel` + `registerMessage` + `NetworkEvent.Context`
- 1.21.1：`CustomPacketPayload` + `StreamCodec` + `IPayloadContext` + `RegisterPayloadHandlersEvent`

当前 `network/ModNetwork.java` 与 `api/forge/ForgePacketContext/Adaptor` 仍是 1.20.1 API，
在 1.21.1 下会编译失败。需要：
1. 33 个包实现 `CustomPacketPayload`，用 `StreamCodec` 编解码
2. `PacketContext` 的 Forge 实现改用 `IPayloadContext`
3. `ModNetwork` 用 `RegisterPayloadHandlersEvent` 注册，`PacketDistributor` 发包
4. 包 id 与 `ports/PACKET-IDS.md` 保持一致

**这是 1.21.1 移植当前最大的剩余障碍。** 不影响 combat/core（攻击/防御核心）本身，
但网络功能未打通前，1.21.1 版本不能算完成。
