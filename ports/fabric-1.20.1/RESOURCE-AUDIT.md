# Fabric 1.20.1 资源与工程结构核对报告

核对时间：2026-12-06
参考工程：`loli-build/`（Forge 1.20.1，CI 绿）
核对对象：`ports/fabric-1.20.1/src/main/resources/`
对比范围：`assets/lolipickaxe/`、`data/`（不含平台配置 mods.toml / fabric.mod.json）

## 一、对比结果汇总

| 项目 | 修复前 | 修复后 |
|---|---|---|
| Fabric 缺失文件 | 6 | 3（均为旧拼写残留，见下） |
| Fabric 多余文件 | 3 | 3（详见下） |
| 同名但内容不同 | 5 | 3（均为旧拼写残留，见下） |
| JSON 解析失败 | 0 | 0 |

修复后两工程资源文件数均为 254。

## 二、已修复内容

1. **lang 文件同步**（用户明确要求一致）：
   - `assets/lolipickaxe/lang/en_us.json`：Fabric 原缺 38 个键，已复制主工程版本。
   - `assets/lolipickaxe/lang/zh_cn.json`：Fabric 原缺 38 个键，已复制主工程版本。
   - `en_us.lang`、`zh_cn.lang`：原已一致，重新覆盖确认。
2. **补齐缺失资源**（主工程有、Fabric 无且有效）：
   - `data/curios/tags/items/curio.json`
   - `data/curios/tags/items/head.json`
   - `data/lolipickaxe/recipes/storage_link.json`

## 三、故意保留的差异（重要）

代码注册名是 **`password_workbench`（work 与 bench 之间无下划线）**：
- `ModBlocks.java`：`register("password_workbench", ...)`
- `ModMenus.java`：`menu("password_workbench", ...)`
- `PasswordWorkbenchBlock.java`：`translatable("block.lolipickaxe.password_workbench")`

而主工程 `loli-build/` 的 data 目录有 3 个带下划线的 **`password_work_bench`** 文件，它们引用的物品 ID `lolipickaxe:password_work_bench` **在代码中不存在**，属于主工程遗留的坏资源（Forge CI 不校验资源引用，所以没暴露）。Fabric 侧现有的 `password_workbench` 版本才是运行时正确的。因此：

- **不补齐**主工程这 3 个坏文件：`models/item/password_work_bench.json`、`loot_tables/blocks/password_work_bench.json`、`recipes/password_work_bench.json`。
- **不删除** Fabric 现有的 `password_workbench` 战利品表/配方——删除会导致工作台无法合成、方块无掉落。
- **不把** `models/item/password_workbench.json` 的 parent 改成主工程的 `lolipickaxe:block/password_workbench`——该模型在两工程均不存在，改了会导致物品贴图丢失；Fabric 现用 `minecraft:block/crafting_table` 可用。
- **不把** `unlock_all.json` / `mineable/pickaxe.json` 里的 ID 改成带下划线的坏 ID。

另外 `data/lolipickaxe/recipes/loli_spawn_egg.json` 仅 Fabric 有：两工程都注册了 `loli_spawn_egg` 物品且都有模型，该配方有效、不导致运行时问题，删除会减少功能，故保留。

剩余 3 缺失 / 3 多余 / 3 内容不同全部由上述拼写差异构成。

## 四、JSON 合法性

Fabric 工程全部 141 个 `.json` / `.mcmeta` 文件均可被 Python `json.load` 解析，无语法错误。

## 五、fabric.mod.json / mixins 引用检查

- `fabric.mod.json` 可解析；`id=lolipickaxe`，`version=${version}`（由 `processResources` 展开）。
- 入口类 3 个均存在：`LoliPickaxe`、`LoliPickaxeClient`、`LoliJeiPlugin`。
- 声明的 `lolipickaxe.mixins.json` 存在，`package=com.anotherstar.lolipickaxe.mixin`，`compatibilityLevel=JAVA_17`。
- mixins.json 中声明的 **26 个 mixin 类（含 client 段）全部有对应 Java 源文件**，无缺失。
- `refmap=lolipickaxe.refmap.json` 与 build.gradle 的 `defaultRefmapName` 一致。

## 六、大卡图处理

`lolicards/` 下 9 张卡图源文件均保留，未删除；`build.gradle` 中的 `exclude` 规则与主工程一致（不进 jar，供 GitHub 实时下载）。

## 七、结论

已修复所有真正会导致运行时问题的资源不一致（lang 缺键、curios tags 缺失、storage_link 配方缺失）。剩余差异均为主工程自身的旧拼写/坏引用，Fabric 侧保持正确 ID，不建议同步。

---

## 八、2026-12-12 重移后的资源状态（最新）

以 `loli-build/` 为源本重新同步：

- 补齐源本有、Fabric 缺失的 4 个资源：
  - `assets/lolipickaxe/blockstates/storage_link_block.json`
  - `assets/lolipickaxe/models/block/storage_link_block.json`
  - `assets/lolipickaxe/models/item/storage_link_block.json`
  - `assets/lolipickaxe/models/item/password_work_bench.json`
- 补齐储物室链接方块的配方 `data/lolipickaxe/recipes/storage_link.json`（配合新增的 `StorageLinkRecipe`）。
- 保留 Fabric 侧 `password_workbench`（无下划线）的战利品表/配方：代码注册名就是 `password_workbench`，
  删除会导致工作台无掉落/不可合成。
- 资源总数：**258**（源本 257 + `fabric.mod.json`，含上述补齐文件）。
