# NeoForge 1.21.4 移植

> 从 `ports/neoforge-1.21.1/` 整体复制升级。目标 Minecraft **1.21.4** / NeoForge **21.4.90** / Java 21。

## 进度（截至 2026-12-06）

- [x] 复制 1.21.1 全部 186 个文件（181 个 Java + 5 个工程/资源文件）到本目录
- [x] `gradle.properties`：`minecraft_version=1.21.4`、`neoforge_version=21.4.90`
- [x] `neoforge.mods.toml`：MC `versionRange="[1.21.4,1.22)"`，NeoForge 依赖 `[21.4,)`
- [x] `build.gradle`：`archivesName ...1.21.4-neoforge`、Java 21 toolchain、ModDev 2.0.66、注释/可选依赖路径同步
- [x] `settings.gradle`：`rootProject.name = 'LoliPickaxe-neoforge-1.21.4'`
- [x] 源码适配 1.21.4 API（详见下表）
- [x] 静态自查：`ports/tools/check-port.py` 与 1.21.1 基线一致（仅 4 个已知误报：`ModBlocks` 的枚举/内部类名）
- [ ] **未构建**：按任务约束禁止运行 gradle/javac/mvn 等任何构建命令，全部改动靠通读 + Mojang 官方映射核对

## 1.21.1 → 1.21.4 API 适配清单

已按官方 1.21.4 映射（`client.txt`）与同仓库 `fabric-1.21.4` 已落地改法逐条核对：

| 位置 | 1.21.1 | 1.21.4 改法 |
|---|---|---|
| `mixin/LivingEntityHealthMixin` | `hurt` | `hurtServer(ServerLevel, DamageSource, float)` |
| `mixin/ItemEntityHurtMixin` | `hurt` | `hurtServer(ServerLevel, DamageSource, float)` |
| `mixin/EntityRemoveMixin`、`mixin/ClientVirtualStateMixin` | `Entity#isInvulnerableTo` | `Entity#isInvulnerableToBase` |
| `mixin/ServerPlayerDefenseMixin` | `ServerPlayer#isInvulnerableTo(source)` | `isInvulnerableTo(ServerLevel, source)`（ServerPlayer 保留方法名但加首参） |
| `mixin/EntitySpawnDropMixin` | `spawnAtLocation(ItemLike/ItemStack[, int/float])` | 4 个重载均新增 `ServerLevel` 首参，描述符与注入签名同步 |
| `combat/Execution`、`combat/TrueDamage` | `hurt` / `kill()` | `hurtServer(level, ...)` / `kill(ServerLevel)`（**仅签名适配，算法未动**） |
| `registry/ModEntities` | `EntityType.Builder.build(String)` | `build(ResourceKey<EntityType<?>>)` |
| `recipe/ModRecipes`、`recipe/StorageLinkRecipe` | `SimpleCraftingRecipeSerializer` + `CraftingContainer` + `RegistryAccess` + `getId/getResultItem/getIngredients/canCraftInDimensions` | `CustomRecipe.Serializer` + `CraftingInput` + `HolderLookup.Provider` + `getType/display/getRemainingItems` |

**无需改动**（已核对 1.21.4 映射，确认 API 未变）：

- `DataComponents.CUSTOM_DATA` / `CustomData.of(copyTag)` / `ItemStack.get|set|remove(DataComponentType)`：与 1.21.1 一致，`ItemDataHolder` 的读-改-写语义保持不变
- `Enchantment.definition(HolderSet, int, int, Cost, Cost, int, EquipmentSlotGroup...)`：1.21.4 仍保留 7 参重载（另有新增的 8 参 `primaryItems` 重载），`ModEnchantments` 现调用仍然合法
- `RegisterPayloadHandlersEvent` + `CustomPacketPayload` / `PayloadRegistrar.playToServer|playToClient`：网络层保持原样，包 id 0..32 与 `ports/PACKET-IDS.md` 一致
- `TileEntity`/`BlockEntity`、`Capabilities.*`、`IMenuTypeExtension` 等 NeoForge 扩展点

## 约束遵守

- `combat/` 11 个文件攻击/防御算法一行未改（`Execution`/`TrueDamage` 仅 API 签名适配）；完全体攻击、真伤储存阈值、虚拟引擎四层拦截、每 tick 对账等语义保持
- 网络层沿用 `CustomPacketPayload`，包 id 未重排
- `ProjectEIntegration`、`InfiniteEnergy`、`ClientKeybinds` 等可选模组仍为 stub，无硬前置
- Curios/Mekanism/JEI 相关功能维持 1.21.1 的软兼容/降级行为

## 不确定点 / 待人工核对

1. **未真实编译**：受任务约束未构建，`21.4.90` 是否为本机 Maven 可见的最新稳定版、ModDev `2.0.66` 插件对 1.21.4 的兼容性需在 CI 首跑时确认。
2. **Mixin 目标**：以上描述符已对照 Mojang 官方混淆映射核对；若 NeoForge 对 `isInvulnerableToBase`/`hurtServer` 另有补丁改名，需按实际反编译结果微调。
3. **配方序列化**：`CustomRecipe.Serializer` 要求配方带 `CraftingBookCategory` 构造参数，已按 Fabric 1.21.4 的等价改法落地；JEI 显示用的 `display()` 目前返回空/`氪金萝莉`，配方书可见性需运行时确认，不影响实际合成判定算法。
4. **同时刻其它代理改动**：本目录的网络层/部分 combat 文件有父代理并行写入的 1.21.4 适配，README 以当前工作区实际内容为准。
