# Fabric 1.21.4 移植工程

基于 `ports/fabric-1.21.1/` 复制而来，目标 Minecraft 1.21.4 / Java 21。
按任务约束**未运行任何构建命令**；本轮按官方 1.21.4 Mojang mappings 逐条核对并修复
1.21.2+ 的原版 API 大改，`combat/` 算法一行未改（仅做签名适配）。

## 构建配置
- `gradle.properties`：`minecraft_version=1.21.4`、`loader_version=0.16.10`、
  `fabric_version=0.119.4+1.21.4`、`archives_base_name=LoliPickaxe-fabric-1.21.4`。
- `build.gradle`：fabric-loom `1.10.5`（1.21.4 对应稳定线），Gradle wrapper 8.11.1。
- `fabric.mod.json`：`minecraft ~1.21.4`、`java >=21`、`fabricloader >=0.16.0`。
- `pack.mcmeta`：`pack_format 48`。
- `lolipickaxe.mixins.json`：`compatibilityLevel JAVA_21`。

## 1.21.2+ API 适配（本轮）
完整清单见 `STATUS.md`，摘要：
- `Tier` → `ToolMaterial`（record，改为持有实例）。
- `InteractionResultHolder` / `ItemInteractionResult` 移除：`Item.use`、`Block.useItemOn`
  统一返回 `InteractionResult`；删除 `BlockUseCompat`。
- `HierarchicalModel` 移除：`EntityModel<LivingEntityRenderState>` + RenderState 动画。
- `MobRenderer` 三泛型 + `createRenderState()` / `getTextureLocation(RenderState)`。
- `LivingEntity.hurt` → `hurtServer(ServerLevel,...)`；`Mob.doHurtTarget(ServerLevel,Entity)`。
- `Registry.get` 返回 Optional、`getHolder` 移除、`registryOrThrow` → `lookupOrThrow`、
  `holders()` → `listElements()`。
- `MobSpawnType` → `EntitySpawnReason`；`EntityType.create(Level, reason)`。
- `SimpleCraftingRecipeSerializer` → `CustomRecipe.Serializer` + `PlacementInfo`。
- `GuiGraphics.blit` 新签名（`RenderType.GUI_TEXTURED`）。
- `ItemProperties` 移除：删除生物灵魂 `_end` 模型切换（仅视觉）。
- `ItemCooldowns`、`ServerPlayer.teleportTo`、`PickaxeItem` 构造器等签名适配。

## 约束遵守
- 只改本目录。
- `combat/` 算法未改；只做 `hurtServer` / `kill(ServerLevel)` / `lookupOrThrow` 等签名适配。
- 33 个网络包已是 `CustomPacketPayload` + `StreamCodec`（1.21.1 已完成迁移）。
- 可选模组（Curios / JEI / Mekanism / ProjectE）保持 stub。
- 未写入任何 token。

## 编译状态
未构建（按任务约束）。剩余需真实构建确认的点见 `STATUS.md` 末尾。
