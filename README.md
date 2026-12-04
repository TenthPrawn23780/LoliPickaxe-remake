# LoliPickaxe-remake

氪金萝莉 1.20.1 重制版：Forge 与 Fabric 双版本。

## 目录

- `loli-build/` — Forge 1.20.1-47.4.23
- `loli-fabric/` — Fabric 1.20.1（Loader 0.16.14，Fabric API 0.92.12）
- `tools/` — 构建、开发服务器、双端一致性检查脚本
- `docs/CHANGES.md` — 本次战斗/指令/配置改动说明
- `dist/` — 构建产物（jar + sha256）

## 构建

需要 JDK 17 与 Gradle 8.6+：

```bash
./tools/build.sh
# 或分别构建
gradle -p loli-fabric build
gradle -p loli-build build
```

产物在 `loli-fabric/build/libs` 与 `loli-build/build/libs`。

## 开发服务器

```bash
./tools/run-server.sh fabric
./tools/run-server.sh forge
```

首次启动后把生成的 `eula.txt` 改为 `eula=true`。

## 一致性检查

```bash
python3 tools/parity_check.py
```
