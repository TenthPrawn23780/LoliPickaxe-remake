# 氪金萝莉 多平台移植矩阵

本文档是所有移植工作的施工图。**先看「平台抽象层」，再看目标平台差异。**

---

## 一、平台抽象层（所有移植的前置）

现有代码直接调用了大量 Forge API。要移植，必须先把这些调用收敛到一层接口，
每个 loader 各实现一份。需要抽取的接口：

| 抽象接口 | 现在直接用的 Forge API | 用途 |
|---|---|---|
| `Platform` | `FMLPaths`、`ModList`、`FMLJavaModLoadingContext` | 路径、模组探测、生命周期 |
| `RegistryHelper` | `DeferredRegister`、`RegistryObject` | 物品/方块/实体/菜单/音效/附魔/配方注册 |
| `EventBridge` | `@Mod.EventBusSubscriber`、`@SubscribeEvent`、`MinecraftForge.EVENT_BUS` | 玩家 tick、实体受伤/死亡、方块破坏、交互、网络 |
| `ConfigStore` | 自研 JSON 配置（已是纯 Java，只需换路径 API） | 配置读写 |
| `NetworkHelper` | `SimpleChannel`、`NetworkRegistry` | 客户端↔服务端包 |
| `ItemData` | `ItemStack.getTag()/getOrCreateTag()`（1.20.1）| 升级等级、伤害储存、储物室数据 |
| `CapabilityBridge` | `ForgeCapabilities.ENERGY`、`IFluidHandlerItem`、Mekanism gas/heat | 能量/流体/气体/热量 |
| `CuriosBridge` | `CuriosCompat`（已有软兼容，可保留为可选实现） | 饰品栏 |
| `DistHelper` | `DistExecutor`、`Dist.CLIENT` | 客户端/服务端分离 |

**关键结论**：`ItemData` 是 1.21.x 移植的最大障碍——1.21 起 NBT 被 DataComponents 取代。
建议在抽象层里统一成 `ItemData` 接口（读/写任意键值），
1.16.5/1.20.1 用 NBT 实现，1.21.x 用 `DataComponents.CUSTOM_DATA` 实现。

---

## 二、目标平台差异（按改动量从小到大）

### 1. Fabric 1.20.1 —— 改动最小，建议第一个做
- **MC 版本相同**，NBT / 实体 / 属性 / 伤害系统全部一致，业务逻辑几乎零改动
- 需要重写：
  - `fabric.mod.json` 取代 `mods.toml`
  - 事件：Forge 事件 → Fabric API 回调（`ServerTickEvents`、`PlayerTickEvents`、`ServerLivingEntityEvents.AFTER_DEATH`、`UseBlockCallback`、`AttackBlockCallback` 等）
  - 网络：`SimpleChannel` → `ServerPlayNetworking` / `ClientPlayNetworking`
  - 能力：`ForgeCapabilities.ENERGY` → `TeamReborn Energy` lookup 或直接删掉该功能
  - Mixin：去掉 ForgeGradle refmap，改用 Loom 的 `mixin` 配置
  - 配置界面：Forge 的 `Screen` 体系相同，可复用
- **饰品栏按用户要求暂不适配**，`CuriosCompat` 在 Fabric 下返回空
- 风险点：`@Mod.EventBusSubscriber` 遍布 15+ 个类，需要一个 `EventBridge` 逐个接管

### 2. Forge 1.21.1 / NeoForge 1.21.1 —— 改动集中在数据层
- **NBT → DataComponents**：`ItemStack.getTag()` 全部要换；建议走 `CUSTOM_DATA` 组件
- **Enchantment / MobEffect / Attribute 变成 Holder**：`Enchantments.BINDING_CURSE` → `Holder<Enchantment>`
- **`SwordItem` 系被移除**：`LoliPickaxeItem` 需改为继承 `Item` + 自定义 `TieredItem` 行为
- **`Item.Properties` 变化**：`stacksTo` / `rarity` 等
- **NeoForge 额外**：事件总线从 `MinecraftForge.EVENT_BUS` 改为 `NeoForge.EVENT_BUS`，
  `@Mod.EventBusSubscriber` 仍在但包名变化，`DeferredRegister` 语义微调
- 与 1.21.1 相比，1.21.4 又多一轮 API 变动（`ItemStack` 组件、`DataComponentType` 注册）

### 3. Forge 1.16.5 —— 改动最大，建议最后做
- **Java 8**，不能用 `record`、`var`、switch 表达式、文本块
- 注册 API 是旧版 `DeferredRegister` + `RegistryEvent`，`RegistryObject` 语义不同
- `Attributes` 字段名不同，`LivingEntity` / `ItemStack` / `Component`（旧名 `ITextComponent`）全变
- Mixin 0.8 + ForgeGradle 3/4，refmap 生成方式不同
- 没有 `DistExecutor.unsafeRunWhenOn` 的同名替代（有 `DistExecutor` 但 API 不同）
- 大量 1.20.1 才有的方法不存在（如 `Entity.teleportTo`、`ServerLevel.getEntitiesOfClass` 的重载）
- **现实评估：这个移植量接近重写**

---

## 三、施工顺序（建议）

1. **完成 1.20.1 Forge 重构**（进行中）
2. 抽出平台抽象层（在 `loli-build` 内部，不改行为）
3. **Fabric 1.20.1**（业务逻辑复用率最高，风险最低）
4. **NeoForge 1.21.1**
5. **Forge 1.21.1**
6. **NeoForge 1.21.4**
7. **Fabric 1.21.1 / 1.21.4**
8. **Forge 1.16.5**（最后）

---

## 四、每个平台的验收标准

- 独立可运行：不依赖任何前置模组（Curios / Mekanism / ProjectE / JEI 全部软兼容，缺失时功能降级不崩溃）
- 攻击强度一致：完全体攻击、真伤储存（1e305 阈值 / 每 tick 1e307）、击杀账本
- 防御强度一致：虚拟引擎读层、写层拦截、包层过滤、实体层拦截、每 tick 对账
- 功能齐全：14+1 种升级、储物室、链接方块、卡片、炸弹、配置界面
- 无萝莉参与时对其他模组零影响
- 热路径 O(1)：`isRemoved`/`getHealth`/`isAlive`/`isDeadOrDying` 注入不得扫描背包

---

## 五、当前状态（实时）

- **1.20.1 Forge**：重构完成，CI 构建验证中（修复了 3 个编译错误）
- **平台抽象层**：已落地 4 组接口
  - `Platform` / `PlatformHolder`：路径与模组探测
  - `LoliRegistry` / `LoliRegistryHolder`：注册表访问
  - `PacketContext` / `ClientPacketHandlers`：网络包与客户端 UI
  - `ItemCapabilities` / `ReflectionBridge`：物品能力与反射桥
- **共享源码**：`shared-sources.txt` 现有 **122 个文件**（含全部 33 个网络包、处决核心 `Execution`、全部 `combat/`）
- **Fabric 1.20.1**：**代码基本完成**（`ports/fabric-1.20.1/`，190+ Java 文件）
  - 事件层 14 个新类 + bridge 扩展已落地
  - 攻击/防御核心共用 `DefenseCore` / `AbsoluteAttack`，强度与 Forge 一致
  - 类引用完整性检查：0 缺失；语法检查：0 错误
  - CI 已新增 Fabric job，正在验证真实编译
- **Forge 1.21.1**：工程骨架 + DataComponents 迁移工具就绪，代码待迁移
- **其余 5 个目标**：仅有工程骨架与移植文档

### 工作量收敛（关键结论）
一开始测得「71 个文件可复用、88 个要重写」。经过平台抽象层重构后，
**已有 122 个文件可原样复用，只剩 37 个需要平台适配**。
攻击/防御核心（`combat/` 全部）、数值公式（`core/` 全部）、全部网络包都在共享层，
这意味着移植时「攻击和防御强度不变」有结构性保证。
// ci refresh 1796545036


## 六、最新状态（2026-12-06）

| 平台 | 源码进度 | 构建验证 |
|---|---|---|
| Forge 1.20.1 | 完整（主工程） | ✅ CI 成功，Release v1.0.0 已发布 |
| Fabric 1.20.1 | 218 个 Java，类引用完整 | ✅ CI 构建成功（47628685314） |
| Forge 1.21.1 | 177 个 Java，类引用完整；网络层待重写 | ⏳ CI 验证中（网络 API 1.21 完全改版） |
| NeoForge 1.21.1 / 1.21.4 | 骨架 + 文档 | 未开始 |
| Fabric 1.21.1 / 1.21.4 | 骨架 + 文档 | 未开始 |
| Forge 1.16.5 | 骨架 + Java8 降级清单 | 未开始 |

### 重要经验
1. **国内 git push 大包会超时**：用分批推送（每次 1-2 个 commit）或 GitHub Contents API
2. **token 绝不能写进仓库文件**：曾触发 GitHub secret scanning 拦截推送，已改为环境变量读取
3. **CI 拆分**：Forge 与 Fabric 用独立 workflow，互不影响状态显示
4. **静态自检工具**：`ports/tools/check-port.py` 可在推送前查类引用缺失/缺 import/括号平衡
