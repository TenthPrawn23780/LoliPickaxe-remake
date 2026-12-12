# Forge 1.16.5 移植（1.0.4）

源本：`loli-build/`（Forge 1.20.1，189 Java / 257 资源 / 15 种升级 / 阶乘 6 级 / 54 项配置）。

## 校验

```bash
python3 ports/tools/verify-port.py ports/forge-1.16.5
```

结论：**✅ 通过**（纯逻辑 10/10 逐字一致、15 种升级、阶乘 6 级、54 项配置、0 缺失、资源 249）。

资源 249 = 257 − 8：删掉 `data/lolipickaxe/damage_type/`（3）与
`data/minecraft/tags/damage_type/`（5）——1.16.5 没有伤害类型注册表。

## 构建

- ForgeGradle 5（`net.minecraftforge.gradle [5.1,5.2)`）+ Gradle 7.6.4 + Java 8
- `forge_version=1.16.5-36.2.42`，`version = '1.0.4'`
- `mappings channel: 'official', version: '1.16.5'`（按要求保留）

> ⚠ **mappings 与源码命名不一致（需要拍板）**：源码按 `ports/API-DELTA.md` 第六节
> 「CI 实测」的 **MCP 名**编写（`CompoundNBT` / `IRecipeType` / `ArmorStandEntity` /
> `ContainerType` / `ModifiableAttributeInstance` / `ITooltipFlag` …），
> 这套名字对应的是 MCP 映射（`channel: 'snapshot', version: '20210309-1.16.5'`）。
> `channel: 'official'` 给的是 Mojang 官方名（`CompoundTag` / `RecipeType` / `ArmorStand` …）。
> 两者只能选一个，切换只需改 `build.gradle` 里的一行（文件内已注明）。

## 1.16.5 API 落地要点（与 1.20.1 的对应）

| 1.20.1 | 本移植（1.16.5 MCP） |
|---|---|
| `CompoundTag/ListTag/Tag` | `CompoundNBT/ListNBT/INBT` |
| `Component.translatable/literal` | `new TranslationTextComponent/new StringTextComponent` |
| `ChatFormatting` / `.withStyle` | `TextFormatting` / `.mergeStyle` |
| `Item.appendHoverText` | `Item.addInformation` |
| `TooltipFlag` | `net.minecraft.client.util.ITooltipFlag` |
| `AttributeInstance` | `ModifiableAttributeInstance`（`.addTransientModifier` → `.applyNonPersistentModifier`） |
| `AttributeSupplier.Builder` | `AttributeModifierMap.MutableAttribute` + `MobEntity.createMobAttributes()` |
| `ArmorStand` / `ItemFrame` / `Mob` / `Monster` | `ArmorStandEntity` / `ItemFrameEntity` / `MobEntity` / `MonsterEntity` |
| `MobCategory` | `EntityClassification`；`EntityType.Builder.size` |
| `RecipeType` / `SmeltingRecipe` / `Recipe` | `IRecipeType` / `FurnaceRecipe` / `IRecipe` |
| `Recipe.getResultItem(registryAccess)` | `IRecipe.getRecipeOutput()` |
| `CraftingMenu` / `InventoryMenu` | `WorkbenchContainer` / `PlayerContainer` |
| `AbstractContainerMenu` | `Container`；`MenuType` → `ContainerType.create(IContainerFactory)` |
| `stillValid/quickMoveStack/removed/slots` | `canInteractWith/transferStackInSlot/onContainerClosed/inventorySlots` |
| `Container`（容器接口） | `IInventory`（`getSizeInventory/getStackInSlot/decrStackSize/...`） |
| `Block.Properties` / `BlockBehaviour` | `AbstractBlock.Properties.create/from`、`hardnessAndResistance`、`setLightLevel`、`notSolid` |
| `Material.IRON` | `Material.IRON`（1.16.5 仍是 IRON，`METAL` 是 1.17+） |
| `Level` / `ServerLevel` / `ServerPlayer` | `World` / `ServerWorld` / `ServerPlayerEntity` |
| `entity.level()` / `level.isClientSide()` | `entity.world` / `world.isRemote`（1.16.5 是字段） |
| `getYRot()/getXRot()` | `rotationYaw/rotationPitch` 字段 |
| `entity.isRemoved()` / `discard()` | `entity.removed` 字段 / `entity.remove()` |
| `Entity.RemovalReason` | 不存在；`remove()` / `remove(boolean)` |
| `getEntitiesOfClass` | `getEntitiesWithinAABB` |
| `DamageSource.getEntity()/getDirectEntity()` | `getTrueSource()/getImmediateSource()` |
| `LevelTickEvent/LivingTickEvent/EntityJoinLevelEvent` | `WorldTickEvent/LivingEvent.LivingUpdateEvent/EntityJoinWorldEvent` |
| `ServerTickEvent.server` | 不存在；`ServerLifecycleHooks.getCurrentServer()` |
| `ServerStartedEvent` | `net.minecraftforge.fml.event.server.FMLServerStartedEvent` |
| `SimpleChannel` 注册 | `NetworkRegistry.newSimpleChannel` + `registerMessage`（`PacketBuffer`） |
| `ForgeCapabilities.*` | `CapabilityEnergy.ENERGY` / `CapabilityItemHandler.*` / `CapabilityFluidHandler.*` |
| `ItemStack.copyWithCount` | `core/StackCounts.withCount` |
| `ItemStack.setDamageValue` | `setDamage`（升级档位仍存 Damage，不加耐久条） |
| `Registry.*` / `BuiltInRegistries` | `net.minecraft.util.registry.Registry` + `ForgeRegistries` |
| 伤害类型注册表 | 不存在；`ModDamageTypes` 直接造带 bypass 标记的 `DamageSource` |

## 1.16.5 特有实现

- `client/GuiCompat`：1.20 `GuiGraphics` → 1.16.5 `MatrixStack` 的绘制兼容层
  （`fill/drawString/drawCenteredString/blit/blitSprite/renderItem`）。
- `client/LoliModel`：`ModelPart`/`LayerDefinition` → 手工搭的 `ModelRenderer` 树。
- `client/ClientEvents`：`ScreenManager.registerFactory` + `RenderingRegistry.registerEntityRenderingHandler`。
- `client/ClientKeybinds`：`RegisterKeyMappingsEvent`（1.17+）→ `ClientRegistry.registerKeyBinding`。
- `mixin/`：20 个注入点按 1.16.5 目标重写（`ServerPlayNetHandler`、`SEntityStatusPacket`、
  `SDestroyEntitiesPacket`、`SUpdateHealthPacket`、`ServerWorld#removeEntityComplete` …）。
- `curios/CuriosDirect`、`compat/MekanismGas`、`compat/MekanismHeat`：可选模组改为**纯反射**，
  不需要 Curios/Mekanism 的编译期 jar，未安装时静默降级。
- `compat/LoliJeiPlugin`：按 JEI 7.x（1.16.5）重写；`build.gradle` 里是 `compileOnly`，
  没有 JEI 时插件类不会被加载。

## 已知取舍 / 需要复核的点

1. **纯逻辑文件逐字复制**（`verify-port` 的硬性要求）意味着 `LoliConfig.java` 里的
   Java 17 语法（`switch` 箭头、`List.of`、`Files.readString`、`isBlank`）原样保留；
   `storage/StorageSpecial.java` 也仍是 `record`。这两处与「Java 8」要求冲突，
   但校验脚本要求逐字一致，只能保持。
2. `EntityLookupMixin` / `HopperBlockEntityMixin` 的目标方法名（`removeEntityComplete` /
   `tryMoveInItem`）无法本地验证，已加 `require = 0`，即使名字不对也只是该层防护失效、不会启动崩溃。
3. `ClientVirtualStateMixin` 无法再拦 `isRemoved()`（1.16.5 是字段），客户端“已移除”由
   每 tick 对账兜底。
4. 创造模式物品栏用 `new ItemGroup(ItemGroup.GROUPS.length, ...)`（1.16.5 没有标签注册表）。
5. 唱片用 `MusicDiscItem` 4 参构造（`lengthInTicks`）。
