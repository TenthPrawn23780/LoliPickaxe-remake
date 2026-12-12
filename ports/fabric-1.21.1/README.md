# Fabric 1.21.1 移植工程

从 `ports/fabric-1.20.1/`（218 个 Java，CI 绿）整体复制升级而来，目标 Minecraft 1.21.1 / Java 21。

## 已完成的适配
1. `gradle.properties`：minecraft 1.21.1、loader 0.16.14、fabric-api 0.115.0+1.21.1、JEI 换 1.21.1 坐标。
2. `build.gradle`：fabric-loom 1.9.2、Java 21 toolchain / release 21。
3. `fabric.mod.json`：`minecraft ~1.21.1`、`java >=21`。
4. DataComponents 迁移：跑 `ports/tools/nbt-to-components.py`，NBT 入口全部收敛到 `ItemDataHolder`；
   已手工修正默认实现（改用 `DataComponents.CUSTOM_DATA`，避免递归）与所有「读-改-写」回写点。
5. 1.21.1 API：删 `MobType`、`RecordItem` 改继承 `Item`、Holder 化（MobEffect/Attribute/Enchantment）、
   `new ResourceLocation` → `fromNamespaceAndPath` 等。

## 约束
- `combat/` 攻击/防御算法一行不改，只做 API 适配。
- 可选模组（Curios / JEI / Mekanism / ProjectE）保持 1.20.1 的 stub 空实现，不引入前置。
- 饰品栏按用户要求不适配。

## 编译状态
未构建（按任务约束禁止运行任何构建命令），仅完成源码通读自查。剩余风险见给主代理的简报。
