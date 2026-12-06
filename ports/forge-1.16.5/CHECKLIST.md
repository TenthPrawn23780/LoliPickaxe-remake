# Forge 1.16.5 移植清单（Java 8）

## 环境差异
- Java 8：不能用 `record`、`var`、switch 箭头、文本块
- Forge 36.x / ForgeGradle 4 / Mixin 0.8
- Mojang 官方映射可用，但方法名与 1.20.1 不同

## 需自动转换（`tools/java8-downgrade.py` 盘点）
- `record` 15 处 → 改成 final 类 + 字段 + 构造器 + getter
- `var` 89 处 → 改成显式类型
- switch 箭头 8 处 → 传统 case + break

## 需手工适配的常见 API
| 1.20.1 | 1.16.5 |
|---|---|
| `Component.translatable` | `new TranslationTextComponent` |
| `Component.literal` | `new StringTextComponent` |
| `ItemStack.getTag()` | 相同（NBT 时代，反而更接近） |
| `Entity.teleportTo` | `moveTo` / `changeDimension` |
| `AABB` 构造 | 相同 |
| `Registry.register` | `Registry.register` + 事件注册 |
| `ForgeRegistries` | 相同概念，包名不同 |
| `ServerLevel` | `World` / `ServerWorld` |
| `EntityType<?>` 泛型 | 部分无泛型 |

## 复用策略
- `combat/core/network/mixin` 的算法**完全复用**，只做语法降级与 API 替换
- 攻击/防御强度不变（数值公式、虚拟引擎、伤害储存算法一行不改）
- 事件层按 EVENT-ADAPT.md 适配

## 状态
- 工程骨架：`gradle.properties`、`mods.toml` 已建
- 代码：**未开始**（等 1.20.1 Forge / Fabric 稳定后再启动）
