# Fabric 1.20.1 移植工程

源本：`loli-build/`（Forge 1.20.1）。本目录是独立的 Fabric 1.20.1 工程，
与源本 Minecraft API 完全一致，只替换平台层：

- 注册：`DeferredRegister` → `Registry.register` + `registry/Reg`
- 事件：Forge 事件总线 → Fabric API 回调 + `bridge/` 事件桥 + Mixin
- 网络：`SimpleChannel` → `ServerPlayNetworking` / `ClientPlayNetworking`（旧版 `PacketByteBuf`）
- 能力：Forge Capabilities → Fabric Transfer API（物品/液体）；能量走可选 TeamReborn 反射
- 物品数据：直接读写 1.20.1 NBT（`ItemData` 抽象，默认 `NbtItemData`）

## 结构

```
src/main/java/com/anotherstar/lolipickaxe/
  api/          平台抽象（与源本逐字一致的纯逻辑接口）
  fabric/       Fabric 平台实现
  platform/     Fabric 事件回调 → bridge 事件
  bridge/       Fabric→Forge 同名事件模拟层
  registry/     Fabric 注册（Reg 持有者）
  link/         储物室链接方块（方块/方块实体/菜单/界面）
  network/      33 个包（27 C→S / 6 S→C，id 与 PACKET-IDS.md 一致）
  mixin/        按 1.20.1 真实签名编写的注入
```

## 构建

- Gradle 8.11.1 + fabric-loom 1.7.4
- `minecraft_version=1.20.1`，`mod_version=1.0.5`
- refmap：`lolipickaxe-1201.refmap.json`（与 `mixins.json` 一致）

本地无构建环境，构建验证走 GitHub Actions。

## 校验

```bash
python3 ports/tools/verify-port.py ports/fabric-1.20.1
```

必须输出「✅ 通过」：纯逻辑 10/10 一致、15 种升级、阶乘 6 级、54 项配置、无 Java 缺失、资源数量正常。
