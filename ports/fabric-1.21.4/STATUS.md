# Fabric 1.21.4 移植状态

目标：Minecraft 1.21.4 / Fabric Loader 0.16.10 / Fabric API 0.119.4+1.21.4 / Java 21。
**本代理按约束未运行 gradle/javac/mvn**，以下为逐条对照官方 1.21.4 Mojang mappings
（`/tmp/mc1214.txt`）后的静态修复结果。

## 本轮已修复的 1.21.2+ API（全部按官方映射核对）

### 1. 类改名 / 移除
| 1.21.1 | 1.21.4 | 处理 |
|---|---|---|
| `world.item.Tier` | `world.item.ToolMaterial`（record） | `LoliTier` 改为持有 `new ToolMaterial(...)` 实例（record 不能被 implements） |
| `world.InteractionResultHolder` | 移除，`Item.use` 直接返回 `InteractionResult` | 7 个文件全部改为 `InteractionResult`；`sidedSuccess(stack, client)` → `client ? SUCCESS : SUCCESS_SERVER` |
| `world.ItemInteractionResult` | 移除，`Block.useItemOn` 返回 `InteractionResult` | 删除 `BlockUseCompat`，3 个方块直接返回 |
| `client.model.HierarchicalModel` | 移除 | `LoliModel extends EntityModel<LivingEntityRenderState>`，`setupAnim(RenderState)` |
| `client.renderer.item.ItemProperties` | 移除（1.21.4 物品模型 JSON 化） | 删除 `ClientEvents` 的 `ItemProperties.register`（生物灵魂 _end 模型切换功能随之移除，仅视觉） |
| `world.entity.MobSpawnType` | `world.entity.EntitySpawnReason` | `LoliAltarBlock` |
| `world.item.crafting.SimpleCraftingRecipeSerializer` | `CustomRecipe.Serializer` | `ModRecipes` |
| `world.item.crafting.PlacementInfo` | 新增接口方法 | 三个配方补 `placementInfo() = NOT_PLACEABLE` |

### 2. 签名 / 泛型变化
- `MobRenderer<T,S,M>` 三泛型 + RenderState：`LoliRenderer` 改为
  `MobRenderer<LoliEntity, LivingEntityRenderState, LoliModel>`，补 `createRenderState()`，
  `getTextureLocation(LivingEntityRenderState)`。
- `PickaxeItem(ToolMaterial,float,float,Properties)`：`SmallLoliPickaxeItem` 构造器改 4 参。
- `LivingEntity.hurt` 移除 → `hurtServer(ServerLevel,DamageSource,float)`：
  `LoliEntity.hurt`、`AreaAttackEvents` 两处调用。
- `Mob.doHurtTarget(Entity)` → `doHurtTarget(ServerLevel,Entity)`：`LoliEntity` 及 AI Goal 调用。
- `Item.getEnchantmentValue()` / `isEnchantable(ItemStack)` 移除（改为 ENCHANTABLE 组件）：
  删除 `AddonItem`、`SmallLoliPickaxeItem` 的覆写。
- `Registry.get(ResourceLocation)` 返回 `Optional`：`UpgradeType`、`LoliBlacklistMenu`、
  `LoliFluidStorage`、`LegacyScreens` 改 `getOptional(...).orElse(...)`。
- `Registry.getHolder(...)` 移除：改 `getOptional(...).map(registry::wrapAsHolder)`；
  `HolderGetter.getHolderOrThrow` → `getOrThrow`。
- `RegistryAccess.registryOrThrow` → `lookupOrThrow`（7 处）。
- `Registry.holders()` → `listElements()`。
- `EntityType.create(Level)` → `create(Level, EntitySpawnReason)`：`LoliAltarBlock`。
- `ServerPlayer.teleportTo(...)` 增加 `Set<Relative>` 与 boolean：`SpaceFoldingPacket` 改 8 参。
- `ItemCooldowns.isOnCooldown(Item)` / `removeCooldown(Item)` → `isOnCooldown(ItemStack)` /
  `removeCooldown(ResourceLocation)`：`PlayerGuardEvents`。
- `GuiGraphics.blit` 7 参移除 → `blit(Function, ResourceLocation, int,int,float,float,int,int,int,int)`：
  6 个界面、8 处调用改用 `RenderType.GUI_TEXTURED`。
- `ItemEnchantments.entrySet()` 元素改为 `Map.Entry`：`getIntValue()` → `getValue()`。
- `Recipe.getResultItem` 移除：`CommonEvents.smelt` 改 `recipe.assemble(SingleRecipeInput, registryAccess)`。
- 配方接口删除 1.21.4 不存在的 `canCraftInDimensions` / `getResultItem` / `getIngredients` 覆写。

### 3. 构建 / 元数据
- `build.gradle`：fabric-loom `1.9.2 → 1.10.5`。
- `fabric.mod.json`：`minecraft ~1.21.4`、`java >=21`、`fabricloader >=0.16.0`。
- `lolipickaxe.mixins.json`：`compatibilityLevel JAVA_21`。

## 仍无法静态确认 / 需真实构建验证
1. **`CustomRecipe.Serializer` 的泛型签名**：按 1.21.4 应为 `Serializer<T extends CraftingRecipe>`，
   本工程用 `new CustomRecipe.Serializer<>(...::new)` 依赖泛型推断；若实际非泛型需去掉 `<>`。
2. **`Recipe.placementInfo()`**：三个动态配方统一返回 `PlacementInfo.NOT_PLACEABLE`，
   配方书不再展示（原实现 `getIngredients()` 本就返回空列表，语义一致）。
3. **Mixin 运行期可达性**（编译不报错）：
   - `EnchantmentHelperMixin` 的 `hasBindingCurse` / `hasVanishingCurse` 在 1.21.1/1.21.4
     映射中均不存在，注入必然失败（1.21.1 遗留问题）。
   - `ServerPlayerDefenseMixin` 假设 `ServerPlayer` 覆写 `isInvulnerableTo(ServerLevel,DamageSource)`。
   - `LivingEntityMixin` 的 `@Redirect` 目标 `actuallyHurt(ServerLevel,...)` 假设仍在 `hurtServer` 内调用。
4. **生物灵魂满档 `_end` 模型**：1.21.4 移除了 Java 侧 `ItemProperties` 注册，功能已删除，
   如需恢复必须改用 `assets/lolipickaxe/items/*.json` 的数据驱动 item model。
5. **JEI**：仍是 stub，`build.gradle` 无 JEI 依赖，不影响编译。

## 约束遵守
- 只改 `ports/fabric-1.21.4/`。
- 未运行 gradle / javac / mvn / git commit / git push。
- `combat/` 算法逻辑未改，仅做 API 签名适配（`hurtServer`、`kill(ServerLevel)`、`lookupOrThrow`）。
- 未写入任何 token。
