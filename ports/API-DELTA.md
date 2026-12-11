# 各平台 API 差异清单（按本工程实际用到的 API 整理）

> 用途：移植时逐条对照，确保「攻击/防御强度与功能」不变。
> 每条都标注了本工程里的具体位置，便于定位。

---

## 一、1.20.1 Forge → 1.20.1 Fabric（改动最小）

| 本工程用法 | 位置 | Fabric 替代 |
|---|---|---|
| `@Mod.EventBusSubscriber` + `@SubscribeEvent` | 15+ 个类 | 显式注册到 Fabric 回调 |
| `TickEvent.ServerTickEvent` | `CommonEvents`、`AbsoluteDefenseEvents`、`AbsoluteAttack` | `ServerTickEvents.END_SERVER_TICK` |
| `TickEvent.PlayerTickEvent` | `PassiveBonusEvents`、`PlayerGuardEvents`、`CuriosSlotsEvents`、`InfiniteEnergyEvents` | `ServerTickEvents.END_SERVER_TICK` 内遍历玩家，或 `ServerPlayerEvents` |
| `LivingAttackEvent` / `LivingHurtEvent` / `LivingDamageEvent` | `LoliDefenseEvents`、`LoliAttackEvents`、`HeldLoliEvents` | **无直接对应**，需 Mixin 注入 `LivingEntity.hurt` + `ServerLivingEntityEvents.ALLOW_DAMAGE` |
| `LivingDeathEvent` | `LoliDefenseEvents`、`LoliEntityDefenseEvents` | `ServerLivingEntityEvents.AFTER_DEATH`（无法取消，需 Mixin 拦 `LivingEntity.die`） |
| `LivingDropsEvent` | `DropGuardEvents`、`CommonEvents` | Mixin 注入 `LivingEntity.dropAllDeathLoot` |
| `PlayerInteractEvent.*` | `MiningEvents`、`RangeConfigEvents` | `AttackBlockCallback`、`UseBlockCallback`、`UseItemCallback` |
| `PlayerEvent.Clone` / `PlayerRespawnEvent` | `DropGuardEvents`、`LoliDefenseEvents`、`PassiveBonusEvents` | `ServerPlayerEvents.COPY_FROM`、`ServerPlayerEvents.AFTER_RESPAWN` |
| `EntityJoinLevelEvent` | `CommonEvents`、`DropGuardEvents` | `ServerEntityEvents.ENTITY_LOAD` |
| `DeferredRegister` + `RegistryObject` | `registry/` 全部 | `Registry.register` + 自定义 holder |
| `SimpleChannel` | `network/ModNetwork` | `PayloadTypeRegistry` + `ServerPlayNetworking`（1.20.5+）或旧版 `ServerPlayNetworking.registerGlobalReceiver` |
| `FMLPaths.CONFIGDIR/GAMEDIR` | `LoliConfig`、`UltimateStorage`、`LoliCardScreens` | `FabricLoader.getConfigDir()` / `getGameDir()` |
| `ModList.get().isLoaded` | `CuriosCompat`、`StorageLinkBlockEntity`、`ProjectEIntegration` | `FabricLoader.isModLoaded` |
| `DistExecutor.unsafeRunWhenOn` | `network/packets/*` | `EnvType.CLIENT` 判断 + 客户端入口类 |
| `ForgeCapabilities.ENERGY` | `compat/InfiniteEnergy`、`InfiniteEnergyEvents` | 删除该功能，或接 TeamReborn Energy（可选） |
| `IFluidHandlerItem` / `FluidUtil` | `storage/FluidSlotHandler`、`storage/LoliFluidContainer` | Fabric Transfer API `FluidStorage` |
| Curios | `curios/` | **按用户要求暂不适配**，返回空 |

**Mixin 可原样保留**（注入逻辑与 loader 无关），只需：
- 去掉 `refmap` 配置
- 把客户端 mixin 拆到 `*.client.mixins.json`（用 `"client": [...]` 数组）

---

## 二、1.20.1 → 1.21.1（Forge / NeoForge / Fabric 共通）

| 1.20.1 | 1.21.1 | 影响面 |
|---|---|---|
| `ItemStack.getTag()/getOrCreateTag()/setTag()` | **移除**，改用 `DataComponents.CUSTOM_DATA`（`CustomData`） | **最大改动**：`core/LoliPickaxeLevels`、`combat/DamageStore`、`storage/*`、`config/LegacyLoliSettings`、`item/*` 全部 |
| `Enchantments.BINDING_CURSE`（`Enchantment`） | `Enchantments.BINDING_CURSE`（`Holder<Enchantment>`） | `mixin/EnchantmentHelperMixin`、`ArmorSlotMixin` |
| `MobEffect` | `Holder<MobEffect>` | `PassiveBonusEvents` |
| `Attributes.ATTACK_DAMAGE`（`Attribute`） | `Holder<Attribute>` | `AttributeEvents`、`HeldLoliEvents` |
| `new ResourceLocation("a","b")` | `ResourceLocation.fromNamespaceAndPath("a","b")` | 多处 |
| `SwordItem` / `TieredItem` | 移除，`Item` + 自定义属性修饰 | `item/LoliPickaxeItem`、`SmallLoliPickaxeItem` |
| `Component.translatable` | 不变 | — |
| `SpawnEggItem` | 需要 `SpawnEggItem` 新构造 | `registry/ModItems` |
| `RecipeSerializer` 注册 | 不变 | `recipe/*` |
| `ClientboundAddPlayerPacket` | 不变 | `event/AbsoluteDefenseEvents` |
| `Entity.teleportTo` | 不变 | 多处 |

**关键结论**：只要把「物品数据读写」收敛到一个 `ItemData` 抽象接口，1.21.x 的移植量可以下降一个数量级。

---

## 三、Forge → NeoForge 1.21.x

| Forge | NeoForge |
|---|---|
| `MinecraftForge.EVENT_BUS` | `NeoForge.EVENT_BUS` |
| `net.minecraftforge.event.*` | `net.neoforged.neoforge.event.*` |
| `@Mod.EventBusSubscriber` | 保留，包名 `net.neoforged.fml.common.EventBusSubscriber` |
| `DeferredRegister.create(ForgeRegistries.X, id)` | `DeferredRegister.create(Registries.X, id)` |
| `ForgeCapabilities.*` | `Capabilities.*`（部分改名） |
| `mods.toml` | `neoforge.mods.toml` |
| `SimpleChannel` | `RegisterPayloadHandlersEvent` + `CustomPacketPayload` |

---

## 四、1.16.5（改动最大，接近重写）

| 1.20.1 | 1.16.5 |
|---|---|
| Java 17 语法（`record`、`var`、switch 表达式、文本块） | **Java 8，全部不能用** |
| `DeferredRegister` + `RegistryObject` | 旧版 `DeferredRegister`，注册事件是 `RegistryEvent.Register` |
| `Component` | `ITextComponent` / `StringTextComponent` |
| `ItemStack.getTag()` | 相同（NBT 时代，反而更接近我们的数据结构） |
| `LivingEntity.getHealth/setHealth` | 相同 |
| `Entity.teleportTo` | `Entity.moveTo` / `changeDimension` 差异大 |
| `ServerLevel.getEntitiesOfClass` | 相同 |
| `DistExecutor.unsafeRunWhenOn` | `DistExecutor.unsafeRunWhenOn`（API 不同） |
| `MobEffects` / `Attributes` | 字段名不同（`Attributes.ATTACK_DAMAGE` 在 1.16 是 `Attributes.ATTACK_DAMAGE`，但注册方式不同） |
| `Enchantments.BINDING_CURSE` | `Enchantments.BINDING_CURSE`（`Enchantment` 直接类型） |
| Mixin 0.8 + ForgeGradle 3/4 | refmap 生成方式不同 |

---

## 五、移植时的「强度不变」检查清单

每个平台移植完成后，必须逐项确认：

- [ ] 完全体攻击：200 tick 击杀账本、跨维度按 UUID 追踪、不攻击自己
- [ ] 真伤储存：单次上限 1e1000、≤1e305 立即结算、超出部分每 tick 最多 1e307、普通/真实分开存
- [ ] 虚拟引擎读层：服务端 `getHealth` 满血、`isDeadOrDying` false、`isInvulnerableTo` true
- [ ] 虚拟引擎写层：`setHealth` / `hurt` / `die` / `remove` / `setRemoved` 拦截
- [ ] 包层：血量包改写、自身移除包剔除、击杀界面包拦截、死亡实体事件拦截
- [ ] 实体层：`EntityLookup.remove` 拦截
- [ ] 每 tick 对账：清 `dead/deathTime`、恢复碰撞/姿态/飞行、最大生命 ≥20、真实血量回满
- [ ] 热路径 O(1)：所有注入点不得扫描背包
- [ ] 无萝莉时零影响
- [ ] 可选模组缺失时不崩溃（Curios / Mekanism / ProjectE / JEI）

## 附：1.21.1 实测 API 差异（来自 registry/event 移植实测）

- `DeferredRegister.create(Registries.X, id)`：常量是**单数**
  `ENTITY_TYPE / BLOCK_ENTITY_TYPE / ENCHANTMENT / BLOCK / ITEM / CREATIVE_MODE_TAB / DAMAGE_TYPE`
- `new ResourceLocation(...)` 公共构造器移除 → `ResourceLocation.fromNamespaceAndPath(...)`
- Holder 化：`MobEffects.X` / `Attributes.X` 是 `Holder<>`；`LivingEntity.getEffect/removeEffect`、
  `MobEffectInstance`、`EnchantmentHelper.getItemEnchantmentLevel` 都收 Holder；
  `instance.getEffect().isBeneficial()` → `.value().isBeneficial()`
- `Enchantment` 从类变 record：用 `Enchantment.definition(...)` + `Enchantment.enchantment(...).build(id)`
- `Item.Properties` 必须加 `.component(DataComponents.CUSTOM_DATA, CustomData.EMPTY)`，否则自定义 NBT 写不进去
- `Player.reviveCaps()` 移除 → `((IForgeEntity) player).revive()`
- `ClientboundAddPlayerPacket` 不存在 → 用 `ClientboundAddEntityPacket(player, new ServerEntity(...))`
- `BlockBehaviour.Properties.copy` → `ofFullCopy`
- ForgeGradle 6 无 `reobfJar` 任务，build.gradle 里不能无条件 `finalizedBy 'reobfJar'`

---

## 六、1.16.5 实测确认的类名/方法名差异（来自 CI 编译反馈，权威）

> 这段是 **CI 真实编译通过/失败** 得到的结论，不是推测。移植 1.16.5 时直接照此写。

| 1.20.1 写法 | 1.16.5 正确写法 | 证据 |
|---|---|---|
| `net.minecraft.nbt.CompoundTag` | `net.minecraft.nbt.CompoundNBT` | 编译失败 → 改名后通过 |
| `net.minecraft.client.util.ITooltipFlag` 之外 | `net.minecraft.item.TooltipFlag` **不存在** | 编译失败 |
| `Item.appendHoverText(...)` | **1.16.5 不存在此方法**，不要覆盖 | 编译失败 |
| `AttributeInstance` | `ModifiableAttributeInstance` | 编译失败 → 改名后通过 |
| `ArmorStand` | `ArmorStandEntity` | 编译失败 |
| `ItemFrame` | `ItemFrameEntity` | 编译失败 |
| `net.minecraft.item.crafting.RecipeType` | `IRecipeType` | 编译失败 |
| `SmeltingRecipe` | `FurnaceRecipe` | 编译失败 |
| `TooltipFlag`（Item 侧） | `net.minecraft.client.util.ITooltipFlag` | 编译失败 |
| `net.minecraftforge.event.server.ServerStartedEvent` | **不存在**；用 `net.minecraftforge.fml.event.server.FMLServerStartedEvent` 或 `WorldEvent.Load` | 编译失败 |
| `net.minecraftforge.fml.network.IForgeContainerType` | **1.17+ 才有**；1.16.5 用 `ContainerType.create(IContainerFactory)` | 最后一个错误，改名后编译推进 |
| `CraftingMenu` | `WorkbenchContainer` | 编译失败 |
| `InventoryMenu` | `PlayerContainer` | 编译失败 |
| `ItemStack.setDamageValue(int)` | `setDamage(int)` | 编译失败 |
| `ModifiableAttributeInstance.addModifier(...)` | 1.16.5 该方法为 **private**，要用 `addTransientModifier` | 编译失败 |
| `Entity.level()` | `entity.level`（字段） | 编译失败 |
| `Entity.level().isClientSide()` | `entity.level.isClientSide`（字段） | 编译失败 |
| `Entity.getYRot()/getXRot()` | `entity.yRot / entity.xRot`（字段） | 编译失败 |
| `Level.getDimensionKey()` | `level.dimension()` | 编译失败 |
| `MobEntity.createMonsterAttributes()` | `MobEntity.createMobAttributes()` | 编译失败 |
| `AttributeSupplier.Builder` | `AttributeModifierMap.MutableAttribute` | 编译失败 |
| `Dynamic` 事件：`ServerTickEvent.server` | **无此字段**，用 `ServerLifecycleHooks.getCurrentServer()` | 事件代理实测 |
| `LevelTickEvent` / `LivingTickEvent` / `EntityJoinLevelEvent` | `WorldTickEvent` / `LivingEvent.LivingUpdateEvent` / `EntityJoinWorldEvent` | 事件代理实测 |
| `LivingIncomingDamageEvent` | `LivingAttackEvent` + `LivingHurtEvent` + `LivingDamageEvent` | 事件代理实测 |
| `ItemEntityPickupEvent` | `EntityItemPickupEvent` | 事件代理实测 |
| `Entity.RemovalReason` | **1.16.5 不存在**（1.17+），`Entity.remove()` / `remove(boolean)` | 编译失败 |

### 1.16.5 已确认可用的锚点（编译通过，可放心引用）
- `net.minecraft.item.IItemTier` 的方法名：`getLevel/getUses/getSpeed/getAttackDamageBonus/getEnchantmentValue/getRepairIngredient`
- `net.minecraft.item.PickaxeItem(IItemTier, int, float, Item.Properties)`
- `net.minecraft.util.ActionResult`（`ActionResult.pass/success`）+ `net.minecraft.util.Hand`
- `Item.use(World, PlayerEntity, Hand)`、`Item.canAttackBlock(BlockState, World, BlockPos, PlayerEntity)`
- `ItemStack.getTag/getOrCreateTag/setTag`（NBT 时代，比 1.21 好写）
- `PlayerEntity.getItemInHand(Hand)`、`player.isShiftKeyDown()`
- `net.minecraft.util.text.ITextComponent / StringTextComponent / TranslationTextComponent`
- `net.minecraft.util.text.TextFormatting`（1.20 的 `ChatFormatting`）
- `ForgeRegistries.ITEMS.getValue(ResourceLocation)`、`net.minecraftforge.fml.RegistryObject`
- `EntityType.Builder.create(EntityFactory, EntityClassification)` + `.build(String)`
