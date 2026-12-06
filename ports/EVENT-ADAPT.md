# 事件层适配清单（43 个处理器）

> 结论：event 包**不做共享**，作为平台适配层保留。
> 原因：事件体直接消费 Forge 的 Event 对象（cancel / setAmount / getSource 等），
> 强行抽成接口会引入一层「TRPG 式事件模型」，反而增加行为漂移风险。
> 真正的业务逻辑（攻击/防御/数值/存储）已经在 `combat/`、`core/`、`storage/` 里，
> 这部分 100% 共享，事件层只负责「把平台事件翻译成对共享核心的调用」。

## 按平台映射

| Forge 事件 | Fabric 对应 | NeoForge 对应 | 需要保留的语义 |
|---|---|---|---|
| `TickEvent.ServerTickEvent` | `ServerTickEvents.END_SERVER_TICK` | 同名 Forge 事件（改包名） | END 阶段、单次 |
| `TickEvent.PlayerTickEvent` | 遍历 `ServerLevel.players()` | 同名 | 每玩家每 tick |
| `TickEvent.ClientTickEvent` | `ClientTickEvents.END_CLIENT_TICK` | 同名 | END 阶段 |
| `LivingAttackEvent` | 无直接对应；Mixin 注入 `LivingEntity.hurt` | 同名 | 可取消、HIGHEST 优先级 |
| `LivingHurtEvent` | `ServerLivingEntityEvents.ALLOW_DAMAGE` + Mixin | 同名 | 可改 amount、可取消 |
| `LivingDamageEvent` | Mixin 注入 `LivingEntity.actuallyHurt` | 同名 | 伤害结算后 |
| `LivingDeathEvent` | `ServerLivingEntityEvents.ALLOW_DEATH` + Mixin | 同名 | 可取消（复活） |
| `LivingDropsEvent` | Mixin 注入 `LivingEntity.dropAllDeathLoot` | 同名 | 可改 drops 列表 |
| `PlayerInteractEvent.LeftClickBlock` | `AttackBlockCallback` | 同名 | 服务端侧、可取消 |
| `PlayerInteractEvent.RightClickItem` | `UseItemCallback` | 同名 | 服务端侧 |
| `PlayerEvent.Clone` | `ServerPlayerEvents.COPY_FROM` | 同名 | isWasDeath |
| `PlayerRespawnEvent` | `ServerPlayerEvents.AFTER_RESPAWN` | 同名 | — |
| `EntityJoinLevelEvent` | `ServerEntityEvents.ENTITY_LOAD` | 同名 | — |
| `ItemTossEvent` | Mixin 注入 `Player.drop` | 同名 | 掉落物引用 |

## 不可妥协的语义（移植时必须逐条核对）

1. **攻击强度**：`LoliCombat.hitWithLoli` / `DamageStore.submit` / `Execution.forceKill` 三个入口的调用次数与顺序不能变。
2. **防御强度**：`VirtualEngine` 的刷新在 `AbsoluteDefenseEvents.onServerTick` 每 tick 执行一次，Fabric/NeoForge 必须保留。
3. **热路径**：`isRemoved`/`getHealth`/`isAlive` 注入点不得调用 `HeldLoliEvents.findUsablePickaxes`（那是每 tick 缓存）。
4. **无萝莉放行**：所有事件入口第一件事是判断「有没有萝莉参与」，没有就 return。

## 事件处理器分布（按文件）

- `LoliDefenseEvents` 5、`LoliAttackEvents` 5、`PassiveBonusEvents` 6、`PlayerGuardEvents` 6、`DropGuardEvents` 8
- `CommonEvents` 4、`HeldLoliEvents` 2、`MiningEvents` 2
- `AbsoluteDefenseEvents`、`AreaAttackEvents`、`AttributeEvents`、`CuriosSlotsEvents`、
  `InfiniteEnergyEvents`、`LoliEntityDefenseEvents`、`RangeConfigEvents` 各 1

共 43 个。每个平台的适配工作量主要在这里。
