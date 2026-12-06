# Fabric 1.21.4 移植

## 进度
工程骨架已建，代码尚未迁移。

## 移植路线
1. 以 `fabric-1.20.1`（已完成的 Fabric 工程）为基础
2. 按 `ports/DATA-COMPONENTS.md` 用 ItemData 抽象替换 NBT 入口
3. 1.21.4 事件 API 与 1.20.1 差异按 `ports/EVENT-ADAPT.md` 适配
4. 饰品栏按用户要求暂不适配（CuriosCompat 保持空实现）

## 复用
- 攻击/防御核心 `combat/` 完全共享，强度不变
