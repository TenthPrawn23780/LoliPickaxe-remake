# NeoForge 1.21.1 移植

## 进度
源码已迁移完成：181 个 Java 文件（原 Forge 177 + 4 个 stub/适配类）。**未执行构建验证**（按任务约束禁止构建）。

## 已完成
- 复制 Forge 1.21.1 全部 177 个 Java 到 `src/main/java/`（combat/ 11 个文件逐字节未改）
- 机械替换包名：`net.minecraftforge.*` → `net.neoforged.*` / `net.minecraft.core.registries.Registries`
- 新建 `build.gradle`（NeoGradle / ModDev 插件，Java 21）与独立 `settings.gradle`
- 网络层按 NeoForge 1.21.1 规范重写：
  - 33 个包实现 `CustomPacketPayload` + `StreamCodec`（复用原 FriendlyByteBuf 编解码逻辑）
  - `RegisterPayloadHandlersEvent` + `PayloadRegistrar.playToServer/playToClient` 单一 `versioned("1")` 注册
  - 发包改用 `PacketDistributor.sendToServer/sendToPlayer`
  - 新增 `network/PacketContextHolder` 适配 `IPayloadContext`
  - 注册顺序与 `ports/PACKET-IDS.md` 完全一致（0..32）
- 事件层适配 NeoForge 差异：`TickEvent.Player/Server/Level` → 独立 `*.Post` 事件；
  `LivingAttackEvent`/`LivingHurtEvent` → `LivingIncomingDamageEvent`；
  `EntityItemPickupEvent` → `ItemEntityPickupEvent`；`MobEffectEvent.Applicable.Result` 枚举等
- 能力层适配：`ForgeCapabilities.*` → `Capabilities.*`（BLOCK/ITEM 子能力），
  `BlockEntity.getCapability` → `level.getCapability(cap, pos, state, be, side)`
- 其它 API：`IForgeMenuType.create` → `IMenuTypeExtension.create`；
  `ForgeSpawnEggItem` → `DeferredSpawnEggItem`；`NetworkHooks.openScreen` → `player.openMenu`；
  `IForgeEntity.revive()` → `IEntityExtension.revive()`；`RegistryObject` → `DeferredHolder`；
  `DistExecutor` → 直接客户端调用（客户端专用类）
- 补齐 4 个 Forge 源工程引用但未提供的类：`ProjectEIntegration`、`InfiniteEnergy`、
  `ClientKeybinds`（均为 stub 空实现），`PacketContextHolder`（NeoForge 适配）

## 与 Forge 1.21.1 的主要差异
| Forge | NeoForge |
|---|---|
| `MinecraftForge.EVENT_BUS` | `NeoForge.EVENT_BUS` |
| `net.minecraftforge.event.*` | `net.neoforged.neoforge.event.*` |
| `TickEvent.PlayerTickEvent` + `Phase.END` | `PlayerTickEvent.Post` |
| `LivingAttackEvent` / `LivingHurtEvent` | `LivingIncomingDamageEvent` |
| `DeferredRegister.create(ForgeRegistries.X, id)` | `DeferredRegister.create(Registries.X, id)` |
| `RegistryObject` | `DeferredHolder` |
| `ForgeCapabilities.*` | `Capabilities.*`（BLOCK/ITEM） |
| `SimpleChannel` | `RegisterPayloadHandlersEvent` + `CustomPacketPayload` |
| `mods.toml` | `neoforge.mods.toml`（已备好） |

## 需人工核对（未做真实编译）
详见最终简报，重点是 `combat/` 内残留的 `reviveCaps()`、伤害事件语义映射、能力 API 调用签名。

## 复用策略
1. combat/core 完全共享，强度不变（combat/ 逐字节一致）
2. 网络包 33 个已经过 `PacketContext` 抽象，只换注册适配层
3. 可选模组（Curios / Mekanism / ProjectE / JEI）保持 stub 空实现
