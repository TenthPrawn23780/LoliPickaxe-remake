# Fabric 1.21.1 移植状态（禁止构建，静态自查）

## 已完成
- 从 `ports/fabric-1.20.1/`（218 个 Java，CI 绿）完整复制 478 个文件。
- 构建配置：minecraft 1.21.1 / loader 0.16.14 / fabric-api 0.115.0+1.21.1 / Java 21、
  fabric-loom 1.9.2、Gradle wrapper 8.11.1、`fabric.mod.json` 依赖 `~1.21.1` / `>=21`。
- DataComponents 迁移：`nbt-to-components.py` 跑完，25 个文件改动；手工修复：
  - `api/ItemDataHolder` 默认实现改为 `DataComponents.CUSTOM_DATA`（脚本造成的递归已消除）；
  - 全部「读-改-写」点补 `setTag` 回写（LoliPickaxeLevels 两份、core/ability Factorial、
    PagedPickaxeStorage 的 saveVirtual/extractAny/insert/setCurPage、LoliGas/Fluid/HeatStorage、
    MiningEvents、DropGuardEvents、StorageLinkBlock、ModCreativeTabs、ModRecipes、卡片与配置包等）。
  - 脚本漏网的 `out`/`cardStack`/`album`/`pick` 变量调用也手工替换。
- 1.21.1 API 适配：
  - `MobType` 覆写删除；`LoliRecordItem` 改继承 `Item`；
  - `Attributes`/`MobEffects`/`Enchantments` Holder 化（AttributeEvents、LoliGameplayEvents、
    LegacyEnchantmentScreen、UpdateEnchantmentsPacket），`AttributeModifier.Operation.ADD_VALUE`；
  - `new ResourceLocation` 全部改 `fromNamespaceAndPath`（13 文件）；
  - `ClientboundAddPlayerPacket` → `ClientboundAddEntityPacket + ServerEntity`（2 处）；
  - `ModItems` 给所有用自定义数据的物品加 `DataComponents.CUSTOM_DATA` 组件；
  - `ModEnchantments` 用 `Enchantment.definition` + `enchantment(...).build(id)` 重建。
- `combat/` 算法未改（仅 `DefenseCore` 一处包类替换，属 API 适配）。
- 可选模组保持 stub，无新增前置；饰品栏未适配。

## 主要剩余编译风险（未构建）
1. **网络层（最大）**：35 个文件使用 `net.minecraft.network.FriendlyByteBuf`（1.21 已移除，
   改为 `RegistryFriendlyByteBuf`）；Fabric 1.21.1 的 `ServerPlayNetworking.send` /
   `ClientPlayNetworking.send` 需要 `CustomPacketPayload`，旧 `send(ResourceLocation, PacketBuf)`
   不可用。33 个包需整体重写为 record + `StreamCodec`。Forge 1.21.1 移植也卡在同一处。
2. **Fabric 事件/网络 API 细节**：`ServerPlayNetworking.registerGlobalReceiver` 现已要求
   `CustomPacketPayload` 的 `PayloadTypeRegistry`；`ModNetwork` 的按 id 分发需改为 payload 类型注册。
3. **可能变动的签名（需真实编译确认）**：
   - `SpawnEggItem(EntityType, ...)` 构造在 1.21.1 是否仍存在（vanilla 可用 Holder 变体）；
   - `CreativeModeTab.builder(Row.TOP, 0)`、`EntityType.Builder.build(String)` 是否仍重载；
   - `ItemEnchantments.of(Map)`、`Enchantment.isCurse()`、`MobEffect.getDisplayName()` 的名称。
4. **Mixin 目标**：多个 `@Inject` 的方法签名/描述符来自 1.20.1，1.21.1 内可能有改动，
   Mixin 注入失败会在运行时报错（编译期不报）。
5. **JEI 插件**：`jei_version=19.21.0.14` 需与 Fabric 1.21.1 的实际发布坐标一致，
   否则 `modCompileOnly` 解析失败。

## 自查结果
- 219 个 Java、括号平衡 0 错误、重复局部变量 0（3 处静态分析误报为不同方法）。
- 残留 NBT 入口 0、递归 0、未回写的 `editableTag` 链式调用 0。
