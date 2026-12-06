# Fabric 1.21.4 移植状态（禁止构建，静态自查）

来源：`ports/fabric-1.21.1/` 全量复制（479 文件）。基准版本 Mojang official server mappings
（1.21.1 vs 1.21.4）逐类 diff，Fabric API/loom 版本经 Maven 元数据确认。

## 已完成
见 README.md。核心配置、Mixin 注入签名、配方接口、注册表构造均已按 1.21.4 映射调整。

## 🔴 阻塞项（必须父代理/用户决策，本代理按约束未改）
1. **`combat/` 与 1.21.4 API 直接冲突**：
   - `combat/TrueDamage.java:28`、`combat/Execution.java:136`：`target.hurt(source, damage)`，
     但 1.21.4 `LivingEntity.hurt(Source,float)` 已移除，改为
     `hurtServer(ServerLevel, Source, float)` / `Entity.hurtOrSimulate`。
   - `combat/Execution.java:466`：`target.kill()` → `kill(ServerLevel)`。
   - 约束要求 combat 算法一行不改；若严格遵守，本工程**无法编译通过**。
     需用户明确授权：要么放开 combat 做纯 API 签名适配（不改算法），
     要么在 1.21.4 放弃该端口。
2. **网络层 33 包未迁移**：`ModNetwork` 与 33 个 `*Packet` 仍用 `FriendlyByteBuf` +
   `ServerPlayNetworking.send(ResourceLocation, buf)`，1.21.4（同 1.21.1）要求
   `CustomPacketPayload` + `PayloadTypeRegistry` + `StreamCodec`。1.21.1 侧也未完成，
   本端口按任务要求记录待办，未重写。包 id 表见 `ports/PACKET-IDS.md`。

## 🟡 高不确定点（需真实构建/运行验证）
1. **Mixin 注入可达性**（仅签名按映射修正，运行期是否命中未验证）：
   - `EntityRemoveMixin` / `ClientVirtualStateMixin` 注入 `isInvulnerableToBase`：
     1.21.4 `LivingEntity`/`ServerPlayer` 重写的是双参 `isInvulnerableTo(ServerLevel,Source)`，
     注入基类方法可能被绕过 → 虚拟无敌/斩杀账本逻辑有失效风险。
   - `LivingEntityMixin` 的 `@Redirect` 目标 `actuallyHurt(ServerLevel,...)`：
     假设 `hurtServer` 内仍调用该方法；若 1.21.4 改为直接内联，注入会 `defaultRequire:1` 失败。
   - `ItemEntity.hurtServer` 是否为正确的伤害入口（客户端由 `hurtClient` 处理）。
2. **配方类：`CustomRecipe.Serializer` 的不确定性**：
   - 1.21.4 `Recipe` 接口新增 `display()` / `placementInfo()` / `recipeBookCategory()`；
     我们仅实现了 `display()` 与 `getType()`，其余走默认方法，需编译确认。
   - `CustomRecipe.Serializer` 的 `Factory` 只收 `CraftingBookCategory`；我们据此把构造器
     从 `(ResourceLocation, CraftingBookCategory)` 改为单参，去掉了 `getId()`（1.21.4 接口已无）。
     此前 1.20.1/1.21.1 源码的构造器与序列化器工厂本就不匹配（疑似一直未编译），需重点复核。
   - 动态配方的 `display()` 返回空列表 / 成品列表，配方书展示效果可能与原版不同（不影响合成逻辑）。
3. **JEI**：1.21.4 Fabric 无官方 JEI artifact。`build.gradle` 使用
   `jei-1.21.4-common-api:20.0.0.1` 作 compile-only；`LoliJeiPlugin` 仍是 1.21.1 API，
   若该坐标解析失败或 API 不匹配，直接删掉 `modCompileOnly` 一行并保留 stub。
4. **SpawnEggItem 颜色**：1.21.4 两参构造移除了颜色参数，生成蛋外观可能与 1.21.1 不同（仅视觉）。
5. **pack_format=48**：1.21.4 资源包格式号；数据包格式号不同，若资源加载异常需复核。
6. **其它来自 1.21.1 的遗留风险**（原样继承）：
   - `EnchantmentHelperMixin` 的 `hasBindingCurse`/`hasVanishingCurse` 在 1.21.1/1.21.4 mappings
     中均不存在（字段 `BINDING_CURSE`/`VANISHING_CURSE` 是 `ResourceKey`），
     注入必然失败——这是 1.21.1 就存在的问题，未在本端口修复。
   - `SpawnEggItem`、`CreativeModeTab.builder(Row.TOP,0)` 等其余签名的重载差异。
   - 事件层 43 个处理器的 Fabric 回调注册是否全部正确。

## 静态自查结果
- 479 个文件（与源工程一致）；Java 源文件括号平衡检查 0 错误。
- `combat/` 目录与源工程逐字节一致（未改一行）。
- 相对源工程共修改 18 个文件：构建配置 3、资源 4、Mixin 10、配方 2、注册 2。
- 未运行 git / gradle / javac / mvn / 任何构建命令。
