# Fabric 1.21.1 移植状态

## 校验

`python3 ports/tools/verify-port.py ports/fabric-1.21.1` → **✅ 通过**

- 纯逻辑文件 10/10 与源本逐字一致
- 15 种升级 / 阶乘 6 级
- 54 项配置
- Java 无缺失（228 个 Java；源本 189 + 平台适配/兼容类）
- 资源 259 个（源本 257 − `mods.toml` + `fabric.mod.json` + 附魔/唱片数据）

## 已同步的源本业务

- `combat/`：攻击/防御/真伤/处决/虚拟引擎与源本一致（仅 API 适配）。
- `event/`：43 个处理器全部落地；每 tick 核心（虚拟引擎刷新、绝对防御、绝对攻击账本、
  伤害储存结算、特效 TNT 引信）均由 `EventBootstrap` / `CommonEvents` / `AbsoluteDefenseEvents`
  / `AbsoluteAttackTickEvent` 注册。
- `client/`：配置/储物室/黑名单/密码台/空间折叠/卡片界面、按键、飞行同步、液体挖掘、
  完全体左键、物体描边、死亡界面拦截、客户端防御兜底全部实现。
- `link/`：链接方块六面 I/O、绑定/解绑、菜单与界面、配方、气体/热量（反射，未安装 Mekanism 时安全降级）。
- `compat/`：JEI 九合一分类；ProjectE EMC 注册/清理（反射）；Mekanism 气体/热量（反射）。
- `storage/`：NBT 全部走 `ItemDataHolder`，读-改-写均回写。

## 与源本有差异、需 CI/实机确认的地方

1. **Mekanism 气体/热量**：Mekanism 无 Fabric 版，且 Fabric 无 Forge Capability；
   本工程用反射访问 `BlockEntity#getCapability`，运行时缺失即返回 false（不崩溃、不伪造数据）。
2. **Forge Energy**：Fabric 无标准能量接口，`compat/InfiniteEnergy.provider()` 返回 null，
   链接方块能量端口不工作；物品/液体端口正常。
3. **ProjectE**：Fabric 无 IMC 通道，注册/清理全部反射调用；未安装 ProjectE 时零影响。
4. **Curios**：按移植指南「Fabric 暂不适配饰品栏」，`CuriosDirect` 保持空实现，
   `CuriosCompat` 的平台探测在 Fabric 上恒为 false。
5. **`FluidSlotHandler`**：Fabric 无 `IFluidHandlerItem`，容器交互只覆盖原版桶与该液体对应的桶；
   容量/存量/注入/抽取语义与源本一致。
6. **`StorageLinkMenu` 坐标同步**：Fabric 的 `MenuType` 不携带打开数据，坐标改由原版
   `ContainerData` 数据槽同步（服务端真实坐标 → 客户端组装 BlockPos）。
7. **JEI**：`modCompileOnly "mezz.jei:jei-1.21.1-fabric:19.21.+"`，动态版本取 19.21.x 最新补丁；
   若 CI 解析失败，需要固定为实际发布坐标。
8. **JukeboxPlayable / EnchantmentHelper.hasBindingCurse / Fabric Transfer API**：
   按 1.21.1 官方映射书写，未经本地编译验证，需 CI 首轮编译确认签名。
9. **Mixin 目标**：`ServerPacketFilterMixin` 注入 1.21.1 的 `send(Packet)Z`，
   `build.gradle` 的 `fixRefmap1211` 会把 Loom 生成的错误 obf 名修正为 `method_52413`。

## 禁止事项（已遵守）

- 未修改 `loli-build/` 任何文件。
- 未运行 gradle / javac。
- 无空方法/stub 业务逻辑（`bootstrap()` 空方法是注册已在类静态初始化完成的平台写法；
  `ClientHandlersHolder.NOOP` 与 `PlatformHolder.FallbackPlatform` 与源本逐字一致）。
