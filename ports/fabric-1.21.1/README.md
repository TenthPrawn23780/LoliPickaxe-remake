# Fabric 1.21.1 移植工程

源本：`loli-build/`（Forge 1.20.1，189 Java / 257 资源，15 种升级、阶乘 6 级、54 项配置）。
本工程以源本为准重新同步，只保留平台适配层（Fabric 注册 / 事件 / 网络 / Mixin）。

## 校验

```bash
python3 ports/tools/verify-port.py ports/fabric-1.21.1
# ✅ 通过：纯逻辑 10/10、15 种升级、阶乘 6 级、54 项配置、无 Java 缺失、资源正常
```

## 构建

- Gradle 8.11.1 + fabric-loom 1.9.2，Java 21 toolchain（`fabric.mod.json` 声明 `java >=17`）。
- `minecraft_version=1.21.1`、loader 0.16.14、fabric-api 0.115.0+1.21.1、`mod_version=1.0.10`。
- refmap 独立命名：`lolipickaxe-1211.refmap.json`（`loom.mixin.defaultRefmapName` 与 `mixins.json` 一致）。
- JEI 仅 `modCompileOnly`（可选模组，运行时由玩家安装）；入口 `jei_mod_plugin`。

## 平台适配要点（与源本逐项对应）

| 源本（Forge 1.20.1） | 本工程（Fabric 1.21.1） |
|---|---|
| `DeferredRegister` / `RegistryObject` | `registry/Reg` + `Registry.register`（`get()` 语义不变） |
| `@Mod.EventBusSubscriber` / `@SubscribeEvent` | `bridge/EventBus` + `bridge/SubscribeEvent`，由 `platform/FabricEvents` 与 Mixin 投递 |
| `TickEvent.*` | `ServerTickEvents` / `ClientTickEvents` / `WorldRenderEvents` |
| `SimpleChannel` | `PayloadTypeRegistry` + `Server/ClientPlayNetworking`（33 个包全部实现 `CustomPacketPayload`，id `p0..p32` 不重排） |
| `ItemStack#getTag` | `api/ItemDataHolder`（`DataComponents.CUSTOM_DATA`，读-改-写必须回写） |
| `ForgeCapabilities.*` | `LinkTransferBridge`：物品/液体走 Fabric Transfer API；能量端口 Fabric 无标准接口 |
| `Curios` | 按用户要求不适配槽位（`CuriosCompat` 在 Fabric 上恒为未安装） |
| `FluidUtil` / `IFluidHandlerItem` | 原版桶与「液体对应的桶」交互（`storage/FluidSlotHandler` 保留同样的容量/存量语义） |
| 附魔注册（代码） | 数据驱动：`data/lolipickaxe/enchantment/auto_furnace.json` |
| `RecordItem` | `DataComponents.JUKEBOX_PLAYABLE` + `data/lolipickaxe/jukebox_song/loli_record.json` |

## 已修正的旧版缺陷

1. 阶乘集合恢复源本 **6 级**（旧版 4 级）。
2. `config/LoliConfig.java` 逐字复制源本 **54 项**（去掉 9 项过时配置，补回 `counterAttack` / `objectOutline`）。
3. 补齐 `client/ClientOutlineEvents.java`（物体描边）与其余 13 个缺失类（链接方块/配方/流体槽/客户端防御等）。
4. `api/ClientHandlersHolder.java` 与源本逐字一致（去掉 NOOP 兜底），并新增
   `fabric/FabricClientPacketHandlers` 在客户端入口注入真实实现，避免收包 NPE。
5. 配置界面不再对内容层做模糊：`LegacyScreens` 改为纯色半透明底，内容画在底板之上、原版控件之前
   （需要压住控件的下拉列表走 `renderOverlay`）。
6. 附魔界面崩溃：附魔列表改从 `level.registryAccess()` 读取，世界未就绪时延后重试，
   不再使用静态空 `RegistryAccess`。
7. 升级材料 `AddonItem` 恢复 `stacksTo(64)`，不使用耐久度；`UpgradeType.item()` 不再永久缓存 AIR。
8. 链接方块补齐：方块/方块实体/菜单/界面/配方/解绑与六面配置包全部实现，
   物品与液体端口通过 Fabric Transfer API 真正搬运。

## 未构建

按任务约束未运行 gradle / javac；编译与运行需由 CI 验证。平台 API 细节风险见 `STATUS.md`。
