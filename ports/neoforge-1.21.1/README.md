# NeoForge 1.21.1 移植工程

从源本 `loli-build/`（Forge 1.20.1，189 个 Java + 257 个资源）重新移植，功能与源本一致。

## 构建

- NeoForge **21.1.268**（1.21.1 分支），ModDevGradle 插件（`net.neoforged.moddev`）
- Gradle **8.11.1**，Java **21**
- 版本号 `mod_version=1.0.4`（`gradle.properties`）
- 元数据文件是 `META-INF/neoforge.mods.toml`（NeoForge 1.21.1 不再读 `mods.toml`）
- Mixin 配置 `lolipickaxe.mixins.json` 通过 jar 清单的 `MixinConfigs` 注册；
  NeoForge 1.20.2 起运行时就是官方映射名，**不需要 refmap**

```bash
cd ports/neoforge-1.21.1
gradle build
```

## 校验

```bash
python3 ports/tools/verify-port.py ports/neoforge-1.21.1
```

结果：✅ 通过（纯逻辑 10/10 一致、15 种升级、阶乘 6 级、54 项配置、0 缺失、资源 258）。

## 与 Forge 1.21.1 版的平台差异（只改平台层，业务逻辑一字不改）

| 层 | Forge 1.21.1 | NeoForge 1.21.1 |
|---|---|---|
| 入口 | `FMLJavaModLoadingContext.get().getModEventBus()` | 构造器注入 `IEventBus` |
| 主总线 | `MinecraftForge.EVENT_BUS` | `NeoForge.EVENT_BUS` |
| 事件注解 | `@Mod.EventBusSubscriber` | `@EventBusSubscriber`（`Bus.MOD` / `Bus.GAME`） |
| tick 事件 | `TickEvent.ServerTickEvent` + `Phase.END` | `ServerTickEvent.Post` / `PlayerTickEvent.Post` / `LevelTickEvent.Post` / `ClientTickEvent.Post` |
| 生物 tick | `LivingEvent.LivingTickEvent` | `EntityTickEvent.Post` |
| 伤害事件 | `LivingAttackEvent` / `LivingHurtEvent` / `LivingDamageEvent` | `LivingIncomingDamageEvent` / `LivingDamageEvent.Pre`（`setNewDamage`） |
| 取消 | `event.setResult(Event.Result.DENY)` | `event.setCanceled(true)`（NeoForge 21 无 `Event.Result`） |
| 拾取 | `EntityItemPickupEvent` + `setCanceled` | `ItemEntityPickupEvent.Pre` + `setCanPickup(TriState.FALSE)` |
| 注册 | `DeferredRegister.create(ForgeRegistries.X)` + `RegistryObject` | `DeferredRegister.createItems/createBlocks/create(Registries.X)` + `DeferredItem`/`DeferredBlock`/`DeferredHolder<K,V>` |
| 网络 | `SimpleChannel` + `messageBuilder` | `RegisterPayloadHandlersEvent` + `PayloadRegistrar.playToServer/playToClient` + `CustomPacketPayload`/`StreamCodec` |
| 发包 | `CHANNEL.send(pkt, PacketDistributor.SERVER/PLAYER)` | `PacketDistributor.sendToServer(pkt)` / `sendToPlayer(player, pkt)` |
| 能力 | `getCapability(...)` 返回 `LazyOptional` | `level.getCapability(...)` / `stack.getCapability(...)` 直接返回实例（可为 null）；物品能力用 `RegisterCapabilitiesEvent.registerItem` |
| 复活玩家 | `((IForgeEntity) player).revive()` | `((IEntityExtension) player).revive()` |
| 菜单类型 | `IForgeMenuType.create` | `IMenuTypeExtension.create` |
| 刷怪蛋 | `ForgeSpawnEggItem` | 原版 `SpawnEggItem`（1.21.1 直接接收 EntityType） |
| 客户端分发 | `DistExecutor.unsafeRunWhenOn` | `FMLEnvironment.dist == Dist.CLIENT` 判定 |

## 网络包方向（源本权威：27 C→S / 6 S→C）

- **S→C 只有 6 个**：`FluidCountsPacket`、`SpecialEntriesPacket`、`StorageDeltaPacket`、
  `SpecialDeltaPacket`、`ClientEffectPacket`、`StorageCountsPacket`
- 其余 27 个全部 C→S（含 `UltimateAttack`、`SpaceFolding`、`UpdatePassword`、`SetPotions`、
  `UpdateCardUrl`、`UpdateEnchantments`、`RefreshHeldItem`、`FlightSync`、`LeftAreaAttack`）
- 包 id `p0..p32` 顺序固定，注册顺序即协议顺序，不得重排

## 已知取舍

1. **Curios / Mekanism / JEI 软兼容**：`curios/CuriosDirect`、`compat/MekanismGas`、
   `compat/MekanismHeat`、`compat/LoliJeiPlugin` 在本工程内没有对应模组的编译期依赖，
   保持「未安装时安全降级」的实现；安装这些模组时饰品栏/气体/热量端口不会启用，
   其余全部功能（含链接方块的物品/液体/能量传输）不受影响。
2. **ProjectE**：按源本实现（反射 + IMC 注册 EMC），未安装时自动跳过。

## 目录

```
src/main/java/com/anotherstar/lolipickaxe/
├── api/            平台抽象（纯逻辑，与源本逐字一致）+ api/neoforge 平台实现
├── block/          方块（祭坛 / 密码工作台 / 三种特效 TNT / 链接方块）
├── client/         客户端界面、渲染、按键、包处理器
├── combat/         绝对攻击 / 绝对防御 / 伤害储存 / 虚拟引擎 / 处决
├── compat/         JEI / Mekanism / ProjectE / 无限能量
├── config/         LoliConfig（54 项）、LegacyGuiConfig、LegacyLoliSettings
├── core/           等级公式、阶乘集合
├── curios/         饰品栏软兼容
├── entity/         萝莉实体
├── event/          16 个事件处理器
├── item/           物品（萝莉镐 / 升级材料 / 卡片 / 唱片 / 炸弹）
├── link/           储物室链接方块
├── menu/           储物室 / 黑名单 / 密码台 / 专属储物室菜单
├── mixin/          20 个注入
├── network/        33 个网络包 + ModNetwork
├── recipe/         4 个动态配方序列化器
├── registry/       物品 / 方块 / 实体 / 附魔 / 创造栏 / 方块实体
├── sound/          音效
└── storage/        储物室 / 液体 / 气体 / 热量 / 特殊条目
```
