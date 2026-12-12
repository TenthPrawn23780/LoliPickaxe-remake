# Fabric 1.20.1 —— 已迁移到仓库已有的 `loli-fabric/` 工程

> ⚠️ 本目录只剩配置/文档，**不要再在这里写 Java 代码**。
> 真正的 Fabric 工程在仓库根目录的 **`loli-fabric/`**，已有 97 个 Java 文件、
> 完整的 `bridge/` 事件模拟层（18 类）与 Fabric 入口。

## 为什么改用它
最初移植时没发现仓库里已有 `loli-fabric/`，在这里搭了空骨架。
发现后已清理重复代码，统一以 `loli-fabric/` 为基础继续移植。

## 现有 Fabric 工程结构
- `bridge/`：自研 Fabric→Forge 事件桥（EventBus / LivingHurtEvent / TickEvent 等 18 类）
- `event/`：已移植的 10 个事件处理器
- `registry/`、`menu/`、`item/`、`storage/`、`mixin/`：平台适配层
- `LoliPickaxe.java`：Fabric `ModInitializer` 入口

## 后续工作
对照主工程 `loli-build/` 的 122 个共享源码（combat/core/network 等），
把主工程后来新增的虚拟引擎、绝对防御、伤害储存等逻辑同步到 Fabric 版本。
详见 `ports/API-DELTA.md`、`ports/EVENT-ADAPT.md`、`ports/PACKET-IDS.md`。
