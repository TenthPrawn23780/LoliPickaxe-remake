# 改动说明（1.20.1）

## 战斗与指令

- **通用强杀**：`LoliCombat.forceKill` 走「原版 hurt → 置 0 血 → die → remove/discard → 60 tick 清理队列」，
  无视目标重写的 `hurt`、`isInvulnerableTo` 与限伤逻辑，可击杀实验假人一类实体。
- **移除指令拦截**：删除 `LoliCommandImmunityEvents`，`/kill @e` 恢复原版行为，不再只对玩家重放。
- **移除跳过提示**：不再发送“已跳过该指令”。
- **攻击强化**：`killRange` 128、`leftKillRange` 64、`blockReachDistance` 16、实体萝莉索敌 96；
  氪金萝莉范围攻击对全部 LivingEntity 生效；所有判死路径统一使用 `loli_kill` 真伤源。
- **防御强化**：受保护目标每 tick 回满血量、清火、满空气、满饱食、清伤害吸收与负面效果；
  虚空自动拉回；取消 `/kill` 等一切伤害与死亡事件。
- **配置界面**：`rootAttack` 的显示文案改为「攻击强度升级 / Attack Power Upgrade」，默认开启。
- **伤害标签**：`loli_kill` / `loli_area` 增加 `bypasses_invulnerability`、`bypasses_effects`、`bypasses_shield`。

## 加载器

- `loli-build/`：Forge 1.20.1-47.4.23。
- `loli-fabric/`：Fabric 1.20.1（Loader 0.16.14 / API 0.92.12），使用 Mojang 官方映射；
  事件通过内部 `bridge` 总线 + Mixin 触达 `LivingEntity.hurt/die/heal`、`Entity.drop/spawnAtLocation`、
  `ItemEntity.playerTouch`、`ServerPlayerGameMode.handleBlockBreakAction`、`Minecraft.startAttack` 等节点。
- 两版 NBT、配置键、网络包语义、菜单、按键、配方、语言键保持一致。
