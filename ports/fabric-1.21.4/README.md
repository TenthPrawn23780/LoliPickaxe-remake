# Fabric 1.21.4 移植工程

基于 `ports/fabric-1.21.1/`（479 个文件）整体复制而来，目标 Minecraft 1.21.4 / Java 21。
按任务约束**未运行任何构建命令**，仅做静态自查；`combat/` 算法一行未改。

## 已完成的配置改动
1. `gradle.properties`：`minecraft_version=1.21.4`、`loader_version=0.16.10`、
   `fabric_version=0.119.4+1.21.4`（确认 Maven 上有该版本）、
   `archives_base_name=LoliPickaxe-fabric-1.21.4`、JEI 改为 `20.0.0.1`。
2. `build.gradle`：fabric-loom `1.9.2 → 1.10.5`（1.21.4 对应稳定线）；
   JEI 依赖改为 `jei-1.21.4-common-api`（Fabric 侧官方未发布 fabric-api artifact，编译期可选）。
3. `fabric.mod.json`：`minecraft ~1.21.4`、描述更新为 1.21.4 移植版。
4. `pack.mcmeta`：`pack_format 15 → 48`（1.21.4 资源包格式）。
5. `lolipickaxe.mixins.json`：`compatibilityLevel JAVA_17 → JAVA_21`，去掉 `refmap`。

## 已完成的 1.21.4 API 适配（依据 Mojang 官方 server mappings 逐条 diff）
- `Entity.spawnAtLocation(...)` 全部重载新增 `ServerLevel` 首参：
  `EntitySpawnDropMixin`、`EntityMixin` 的注入描述符与方法签名同步更新。
- `Entity.isInvulnerableTo(DamageSource)` → `Entity.isInvulnerableToBase(DamageSource)`
  （`EntityRemoveMixin`、`ClientVirtualStateMixin`）；
  `LivingEntity`/`ServerPlayer` 的 `isInvulnerableTo` 改为
  `(ServerLevel, DamageSource)` 双参（`ServerPlayerDefenseMixin`）。
- `LivingEntity.hurt(DamageSource,float)` → `hurtServer(ServerLevel,DamageSource,float)`：
  `LivingEntityMixin`（含 `@Redirect` 目标 `actuallyHurt` 三参）、
  `LivingEntityHealthMixin`、`LivingEntityInvoker` 同步更新。
- `ItemEntity.hurt` → `hurtServer(ServerLevel,...)`：`ItemEntityHurtMixin` 更新。
- `CraftingContainer` → `CraftingInput`、`RegistryAccess` → `HolderLookup.Provider`：
  `ModRecipes`、`StorageLinkRecipe` 的配方签名迁移；
  `SimpleCraftingRecipeSerializer` → `CustomRecipe.Serializer`；
  构造器改为 `(CraftingBookCategory)`；补齐 `getType()` / `display()`，移除 1.21.4 已不存在的
  `getId()` / `getIngredients()` / `getResultItem()` / `canCraftInDimensions()` 覆写。
- `EntityType.Builder.build(String)` → `build(ResourceKey<EntityType<?>>)`（`ModEntities`）。
- `SpawnEggItem(EntityType,int,int,Properties)` → 两参构造（`ModItems`，颜色参数移除）。

## 约束遵守
- `combat/` 所有算法一行未改（但见 STATUS.md 的**阻塞项**）。
- 33 个网络包仍是 1.21.1 的 `FriendlyByteBuf`/`ResourceLocation` 旧通道实现，
  **未迁移到 CustomPacketPayload**，记为待办。
- 可选模组（Curios / JEI / Mekanism / ProjectE）保持 stub；饰品栏不适配。

## 编译状态
未构建（按任务约束）。静态自查：479 个文件、Java 括号平衡 0 错误。
详细剩余风险见 `STATUS.md`。
