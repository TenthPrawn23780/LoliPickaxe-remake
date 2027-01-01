package com.anotherstar.lolipickaxe.combat;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.World;
import net.minecraft.util.RegistryKey;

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
        final RegistryKey<World> dimension;
        final UUID attacker;
        /** 生命代次：目标进入新生命后本任务立即作废。 */
        final long epoch;
        /** 动作编号：保证同一次动作只结算一次。 */
        final long actionId;
        int ticks;
        Task(UUID target, RegistryKey<World> dimension, UUID attacker, int ticks, long epoch, long actionId) {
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

    public static void start(LivingEntity target, PlayerEntity attacker) {
        if (target == null || target.world.isRemote) return;
        if (attacker == null || attacker.world.isRemote || target == attacker) return;
        // 受保护目标（含本模组的实体萝莉与萝莉持有者）永远不进击杀账本。
        if (Protection.isProtectedExact(target)) return;
        if (TASKS.size() >= 64) return;
        long epoch = LoliLifeState.epoch(target.getUniqueID());
        long actionId = LoliActionRegistry.nextActionId();
        TASKS.put(target.getUniqueID(), new Task(target.getUniqueID(),
                target.world.getDimensionKey(), attacker.getUniqueID(), MAX_TICKS, epoch, actionId));
    }

    /** 平台无关的核心 tick：所有 loader 都在自己的服务端 tick 里调用它。 */
    public static void tick(MinecraftServer server) {
        if (server == null || TASKS.isEmpty()) return;
        Iterator<Map.Entry<UUID, Task>> it = TASKS.entrySet().iterator();
        while (it.hasNext()) {
            Task task = it.next().getValue();
            ServerWorld level = server.getWorld(task.dimension);
            Entity entity = level == null ? null : level.getEntityByUuid(task.target);
            if (entity == null) {
                for (ServerWorld candidate : server.getWorlds()) {
                    Entity found = candidate.getEntityByUuid(task.target);
                    if (found != null) { entity = found; level = candidate; break; }
                }
            }
            if (!(entity instanceof LivingEntity)) {
                // 目标暂时被移除也不立刻放弃账本：外部模组可能在同 tick 复活/重建。
                if (--task.ticks <= 0) it.remove();
                continue;
            }
            LivingEntity target = (LivingEntity) entity;
            // 氪金萝莉 + 完全体攻击(rootAttack)：强制立即结算战利品（含抢夺）并跳过死亡动画，
            // 不等 boss 的自定义延迟掉落流程。attacker 在 Task 里按 UUID 记录。
            if (com.anotherstar.lolipickaxe.config.LoliConfig.rootAttack && task.attacker != null) {
                PlayerEntity killer = server.getPlayerList().getPlayerByUUID(task.attacker);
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
            float observedHealth = Execution.readHealthRaw(target);
            boolean observedPresent = level != null && level.getEntity(task.target) != null;
            LoliOutcome.Kind kind = LoliOutcome.classify(observedHealth, target.getMaxHealth(),
                    target.isAlive(), target.deathTime > 0, target.removed, observedPresent);
            LoliOutcome.Path path = LoliOutcome.next(kind);
            if (path == LoliOutcome.Path.DONE) {
                it.remove();
                continue;
            }
            if (path == LoliOutcome.Path.SUPPRESSION) {
                // 目标无法被消灭：转为剥夺其战斗能力（零交互制胜）。
                LoliSuppression.suppress(task.target, level == null ? 0L : level.getGameTime());
            }
            // 处决阶梯：每一 tick 升一级，直到确认目标真的不存在。
            boolean gone = LoliExecutionLadder.advance(target, net.minecraft.util.DamageSource.GENERIC);
            if (gone) {
                it.remove();
                continue;
            }
            float health = Execution.readHealthRaw(target);
            boolean presentInWorld = level != null && level.getEntityByUuid(task.target) != null;
            LoliOutcome.Kind kind = LoliOutcome.classify(health, target.getMaxHealth(),
                    target.isAlive(), target.deathTime > 0, target.removed, presentInWorld);
            if (LoliOutcome.next(kind) == LoliOutcome.Path.SUPPRESSION) {
                LoliSuppression.suppress(task.target, level == null ? 0L : level.getGameTime());
            }
            if (--task.ticks <= 0) it.remove();
        }
    }
}
