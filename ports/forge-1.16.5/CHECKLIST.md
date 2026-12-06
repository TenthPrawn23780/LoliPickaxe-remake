# Forge 1.16.5 移植状态（Java 8 语法降级完成）

## 已完成（本轮）
- 51 个核心 Java（combat/core/storage/api 层）已全部降级到 Java 8 语法：
  - `record` 6 处 -> final 类 + private final 字段 + 构造器 + 同名访问器 + equals/hashCode/toString
  - `var` 13 处 -> 显式类型
  - switch 箭头 14 处 -> 传统 `case X: ... break/return`
  - `instanceof X x` 模式匹配 -> `instanceof X` + 显式强制转换
  - Java 9+ API：`List.of` / `List.copyOf` / `Set.of` -> `Collections.emptyList()` / `ArrayList` 快照 / `Collections.emptySet()`
- 攻击/防御算法：一行未改（仅调整语法形式、局部变量提取）。
- 新增 `build.gradle`（ForgeGradle 4 + Java 8 + Forge 1.16.5-36.2.39 + official mappings）+ `settings.gradle`。

## 语法残留自查（grep）
以下模式均已确认无残留：`record`、`var`、`case X ->`、`return switch`、`instanceof X x`、
`List.of`/`Map.of`/`Set.of`/`copyOf`、文本块、sealed、yield。
（`->` 剩余行均为 Java 8 lambda，合法。）

## API 适配 TODO（语法降级不含，需人工适配才能编译）
| 1.20.1 写法 | 1.16.5 目标 |
|---|---|
| `Entity.teleportTo` | `moveTo` / `changeDimension` |
| `Component.translatable` / `Component.literal` | `new TranslationTextComponent` / `new StringTextComponent` |
| `player.level()` | `player.level` / `player.getLevel()` |
| `RegistryAccess.registryOrThrow(Registries.DAMAGE_TYPE)` | 1.16.5 无此 API，改用 DamageSource 构造器 |
| `net.minecraft.core.registries.Registries` / `BuiltInRegistries` | `net.minecraft.util.registry.Registry` |
| `ForgeCapabilities.*` | `CapabilityInject` / 旧常量 |
| `LazyOptional.orElse` | 可能需 `.orElseGet` / `.map(...).orElse(...)` |
| `ClientboundSetHealthPacket` / `ClientboundAddPlayerPacket` 包名与构造参数 | 按 1.16.5 实际签名调整 |
| `AbstractContainerMenu` 构造签名 | 与 1.20.1 不同 |
| Mixin 0.8 配置 / refmap | 需按 FG4 + Mixin 0.8 调整 |

## 状态
- 语法层：**完成**
- API 适配 / 编译验证：**未开始**（按任务要求不运行构建命令）
