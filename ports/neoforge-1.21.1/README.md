# NeoForge 1.21.1 移植

## 进度
工程骨架已建，代码尚未迁移。

## 与 Forge 1.21.1 的差异
| Forge | NeoForge |
|---|---|
| `MinecraftForge.EVENT_BUS` | `NeoForge.EVENT_BUS` |
| `net.minecraftforge.event.*` | `net.neoforged.neoforge.event.*` |
| `DeferredRegister.create(ForgeRegistries.X, id)` | `DeferredRegister.create(Registries.X, id)` |
| `ForgeCapabilities.*` | `NeoForge.ModCapabilities.*` 或原版 DataComponents |
| `SimpleChannel` | `RegisterPayloadHandlersEvent` + `CustomPacketPayload` |
| `mods.toml` | `neoforge.mods.toml`（已备好） |

## 复用策略
1. 先完成 Forge 1.21.1（见 `../forge-1.21.1/`）
2. 复制其源码到本工程
3. 机械替换上表的包名/API
4. 网络层 33 个包已经过 `PacketContext` 抽象，只需换注册适配层
5. 攻击/防御核心（combat/）完全共享，强度不变
