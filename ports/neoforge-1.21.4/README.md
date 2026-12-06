# NeoForge 1.21.4 移植

## 进度
工程骨架已建（`gradle.properties`、`neoforge.mods.toml`），代码尚未迁移。

## 移植路线
1. 等待 `forge-1.21.1` 与 `neoforge-1.21.1` 完成
2. 以 NeoForge 1.21.1 为基础，升级到 1.21.4 API
3. 1.21.4 额外变动：DataComponents 组件注册、部分事件签名调整

## 复用
- `combat/core/network/mixin` 全部共享（128 个文件）
- 攻击/防御强度与 1.20.1 完全一致
