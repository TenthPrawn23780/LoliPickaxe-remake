package com.anotherstar.lolipickaxe.combat;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.resources.ResourceKey;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * 完全体绝对攻击：
 * 不依赖目标是否取消 LivingHurtEvent、是否无敌、是否创造模式，也不针对任何模组。
 * 命中后建立一个短期“击杀账本”，每 tick 重新执行原版 die + 血量归零 + 字段清理，
 * 直到目标确实被移除或账本过期。账本条目很少，不会造成卡顿。
 */
public final class AbsoluteAttack {

    private static final int MAX_TICKS = 200;
    private static final class Task {
        final UUID target;
        final ResourceKey<Level> dimension;
        final UUID attacker;
        /** 生命代次：目标进入新生命后本任务立即作废。 */
        final long epoch;
        /** 动作编号：保证同一次动作只结算一次。 */
        final long actionId;
        int ticks;
        Task(UUID target, ResourceKey<Level> dimension, UUID attacker, int ticks, long epoch, long actionId) {
            this.target = target; this.dimension = dimension; this.attacker = attacker;
            this.ticks = ticks; this.epoch = epoch; this.actionId = actionId;
        }
    }
    private static final Map<UUID, Task> TASKS = new java.util.concurrent.ConcurrentHashMap<>();

    private AbsoluteAttack() {}

    /** 该目标正在被绝对攻击：读状态也强制为“正在死亡”。 */
    public static boolean isCondemned(java.util.UUID id) {
        return id != null && TASKS.containsKey(id);
    }

    public static void start(LivingEntity target, Player attacker) {
        if (target == null || target.level().isClientSide()) return;
        if (attacker == null || attacker.level().isClientSide() || target == attacker) return;
        // 受保护目标（含本模组的实体萝莉与萝莉持有者）永远不进击杀账本。
        if (Protection.isProtectedExact(target)) return;
        if (TASKS.size() >= 64) return;
        long epoch = LoliLifeState.epoch(target.getUUID());
        long actionId = LoliActionRegistry.nextActionId();
        TASKS.put(target.getUUID(), new Task(target.getUUID(),
                target.level().dimension(), attacker.getUUID(), MAX_TICKS, epoch, actionId));
    }

    /** 平台无关的核心 tick：所有 loader 都在自己的服务端 tick 里调用它。 */
    public static void tick(MinecraftServer server) {
        if (server == null || TASKS.isEmpty()) return;
        Iterator<Map.Entry<UUID, Task>> it = TASKS.entrySet().iterator();
        while (it.hasNext()) {
            Task task = it.next().getValue();
            ServerLevel level = server.getLevel(task.dimension);
            Entity entity = level == null ? null : level.getEntity(task.target);
            if (entity == null) {
                for (ServerLevel candidate : server.getAllLevels()) {
                    Entity found = candidate.getEntity(task.target);
                    if (found != null) { entity = found; level = candidate; break; }
                }
            }
            if (!(entity instanceof LivingEntity target)) {
                // 目标暂时被移除也不立刻放弃账本：外部模组可能在同 tick 复活/重建。
                if (--task.ticks <= 0) it.remove();
                continue;
            }
            // 氪金萝莉 + 完全体攻击(rootAttack)：强制立即结算战利品（含抢夺）并跳过死亡动画，
            // 不等 boss 的自定义延迟掉落流程。attacker 在 Task 里按 UUID 记录。
            if (com.anotherstar.lolipickaxe.config.LoliConfig.rootAttack && task.attacker != null) {
                Player killer = server.getPlayerList().getPlayer(task.attacker);
                if (killer != null) {
                    com.anotherstar.lolipickaxe.combat.ForcedLootDrop.forceDropAndSkipDeathAnim(target, killer, level);
                }
            }
            // 生命代次校验：目标若已进入新生命，本任务立即作废。
            if (!LoliLifeState.sameEpoch(task.target, task.epoch)) {
                it.remove();
                continue;
            }
            // 观察结果 → 选择下一步原理（多态处决）。
            float health = Execution.readHealthRaw(target);
            boolean presentInWorld = level != null && level.getEntity(task.target) != null;
            LoliOutcome.Kind kind = LoliOutcome.classify(health, target.getMaxHealth(),
                    target.isAlive(), target.isDeadOrDying(), target.isRemoved(), presentInWorld);
            LoliOutcome.Path path = LoliOutcome.next(kind);
            if (path == LoliOutcome.Path.DONE) {
                it.remove();
                continue;
            }
            if (path == LoliOutcome.Path.SUPPRESSION) {
                // 目标无法被消灭：转为剥夺其战斗能力（零交互制胜）。
                LoliSuppression.suppress(task.target, level == null ? 0L : level.getGameTime());
                Execution.forceKill(target, target.damageSources().genericKill(), false, false,
                        task.actionId, task.epoch);
            } else {
                // 不改创造模式：直接走原版 die/血量写入，创造模式也不能免疫。
                target.setInvulnerable(false);
                target.setInvisible(false);
                target.invulnerableTime = 0;
                target.hurtTime = 0;
                target.setAbsorptionAmount(0.0F);
                Execution.forceKill(target, target.damageSources().genericKill(), false, false,
                        task.actionId, task.epoch);
                Execution.setHealthRaw(target, 0.0F);
                Execution.forceCustomHealthBig(target, java.math.BigDecimal.ZERO);
                Execution.forceDeathFields(target);
            }
            if (--task.ticks <= 0) it.remove();
        }
    }
}
