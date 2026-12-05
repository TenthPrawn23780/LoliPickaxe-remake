# LoliPickaxe-remake

氪金萝莉 1.20.1 重制版：构建与发布只走 Forge。

## 目录

- `loli-build/` — Forge 1.20.1-47.4.23
- `loli-fabric/` — Fabric 1.20.1（Loader 0.16.14，Fabric API 0.92.12）
- `tools/` — 构建、开发服务器、双端一致性检查脚本
- `docs/CHANGES.md` — 本次战斗/指令/配置改动说明
- `dist/` — 构建产物（jar + sha256）

## 构建 jar

唯一入口是 `tools/build-jar.sh`（本地与 GitHub Actions 共用）。

需要 JDK 17 与 Gradle 8.8（GitHub Actions 由 setup-gradle 提供）。

```bash
bash tools/build-jar.sh
```

脚本会：检查 JDK 17 → 使用系统 Gradle（或补全 wrapper 后的 `gradlew`）→ 准备 JEI 编译依赖 → 只构建 `loli-build` → 把 jar 复制到 `dist/` 并输出 sha256。

产物：`dist/LoliPickaxe-remake-1.20.1-1.0.0.jar`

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
