# Fabric 1.20.1 移植说明

## 为什么先做这个
MC 版本与现有 Forge 版完全一致，NBT、实体、属性、伤害系统全部相同，
业务逻辑（`combat/`、`core/`、`event/` 的算法部分、`storage/` 的数据结构）可以**原样复用**。
只需要替换平台层。

## 需要替换的平台 API

| 原 Forge | Fabric 替代 |
|---|---|
| `@Mod.EventBusSubscriber` + `@SubscribeEvent` | `ServerTickEvents` / `PlayerTickEvents` / `ServerLivingEntityEvents` / `UseBlockCallback` / `AttackBlockCallback` / `ServerPlayConnectionEvents` |
| `DeferredRegister` + `RegistryObject` | 直接 `Registry.register(...)`，或自建 `RegistryHolder` |
| `SimpleChannel` | `ServerPlayNetworking` / `ClientPlayNetworking` |
| `FMLPaths` | `FabricLoader.getInstance().getConfigDir()` |
| `ModList.get().isLoaded` | `FabricLoader.getInstance().isModLoaded` |
| `DistExecutor` | `EnvType.CLIENT` 判断 + 独立客户端入口 |
| `ForgeCapabilities.ENERGY` | 删除该功能，或接 TeamReborn Energy（可选软兼容） |
| `IFluidHandlerItem` | Fabric Transfer API（`FluidStorage`） |
| Curios | **按用户要求暂不适配**，`CuriosCompat` 返回空 |
| Forge 配置界面 | 屏幕代码可直接复用（都是原版 `Screen`） |

## 不变的部分
- 所有 Mixin 注入逻辑（去掉 refmap 即可）
- `VirtualEngine` 虚拟引擎（纯 Java）
- `DamageStore` / `Execution` / `AbsoluteAttack`（纯 Java + 原版 API）
- 配置 JSON 结构
- 所有数值公式

## 关键风险
1. 15+ 个 `@Mod.EventBusSubscriber` 类需要逐个改造成显式注册，漏一个就少一个功能
2. Fabric 没有 Forge 的 `LivingHurtEvent`，需要用 `ServerLivingEntityEvents.ALLOW_DAMAGE` + Mixin 组合实现同等拦截能力
3. 网络包需要重写序列化层（`FriendlyByteBuf` 仍在，可复用）
