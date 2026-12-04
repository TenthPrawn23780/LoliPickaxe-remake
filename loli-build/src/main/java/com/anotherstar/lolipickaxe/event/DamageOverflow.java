package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.ability.Factorial;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * 溢出伤害池：单次超过 1e305 的伤害先结算 1e305，剩余部分按攻击者保存，
 * 每 tick 结算 1e307（不足 1e307 结算剩余），普通伤害与真实伤害分开存。
 * 攻击者退出游戏后仍然继续结算。
 */
public final class DamageOverflow {

    public static final BigDecimal IMMEDIATE = BigDecimal.TEN.pow(305);
    public static final BigDecimal PER_TICK = BigDecimal.TEN.pow(307);
    public static final BigDecimal MAX = Factorial.MAX_BIG;

    private static final Map<UUID, Map<UUID, Entry>> POOLS = new HashMap<>();

    private DamageOverflow() {}

    private static final class Entry {
        final UUID target;
        final ResourceKey<Level> dimension;
        BigDecimal normal;
        BigDecimal truth;
        boolean execute;
        int missingTicks;

        Entry(UUID target, ResourceKey<Level> dimension, BigDecimal normal, BigDecimal truth, boolean execute) {
            this.target = target;
            this.dimension = dimension;
            this.normal = clamp(normal);
            this.truth = clamp(truth);
            this.execute = execute;
        }
    }

    private static BigDecimal clamp(BigDecimal value) {
        if (value == null || value.signum() <= 0) return BigDecimal.ZERO;
        return value.compareTo(MAX) > 0 ? MAX : value;
    }

    /** 提交一次伤害；超过 1e305 的部分进入攻击者的溢出池。 */
    public static void submit(Player attacker, LivingEntity target, BigDecimal normal, BigDecimal truth) {
        submit(attacker, target, normal, truth, false);
    }

    public static void submit(Player attacker, LivingEntity target, BigDecimal normal, BigDecimal truth, boolean execute) {
        if (attacker == null || target == null || target.level().isClientSide() || target.isRemoved()) return;
        if (target instanceof Player player && LoliCombat.isProtected(player)) return;
        BigDecimal n = clamp(normal);
        BigDecimal t = clamp(truth);
        if (n.signum() <= 0 && t.signum() <= 0) return;

        BigDecimal immediateNormal = n.min(IMMEDIATE);
        BigDecimal immediateTruth = t.min(IMMEDIATE);
        if (immediateNormal.signum() > 0) LoliCombat.dealNormal(target, attacker, immediateNormal);
        if (!target.isRemoved() && immediateTruth.signum() > 0) {
            LoliCombat.dealTrue(target, attacker, immediateTruth);
        }

        BigDecimal leftNormal = n.subtract(immediateNormal);
        BigDecimal leftTruth = t.subtract(immediateTruth);
        if (target.isRemoved() || !target.isAlive()) return;
        if (leftNormal.signum() <= 0 && leftTruth.signum() <= 0) return;

        ResourceKey<Level> dimension = target.level().dimension();
        Map<UUID, Entry> pool = POOLS.computeIfAbsent(attacker.getUUID(), id -> new HashMap<>());
        Entry existing = pool.get(target.getUUID());
        if (existing != null && existing.dimension.equals(dimension)) {
            // 同一攻击者对同一目标的多段伤害合并，不能互相覆盖。
            existing.normal = clamp(existing.normal.add(leftNormal));
            existing.truth = clamp(existing.truth.add(leftTruth));
            existing.execute = existing.execute || execute;
        } else {
            pool.put(target.getUUID(), new Entry(target.getUUID(), dimension, leftNormal, leftTruth, execute));
        }
    }

    public static void tick(MinecraftServer server) {
        if (server == null || POOLS.isEmpty()) return;
        for (Map.Entry<UUID, Map<UUID, Entry>> attackerEntry : POOLS.entrySet()) {
            Iterator<Map.Entry<UUID, Entry>> it = attackerEntry.getValue().entrySet().iterator();
            while (it.hasNext()) {
                Entry entry = it.next().getValue();
                ServerLevel level = server.getLevel(entry.dimension);
                Entity entity = level == null ? null : level.getEntity(entry.target);
                if (!(entity instanceof LivingEntity target) || target.isRemoved() || !target.isAlive()) {
                    if (entity == null && level != null) {
                        entry.missingTicks++;
                        if (entry.missingTicks < 6000) continue;
                    }
                    it.remove();
                    continue;
                }
                entry.missingTicks = 0;
                Player attacker = server.getPlayerList().getPlayer(attackerEntry.getKey());

                if (entry.normal.signum() > 0) {
                    BigDecimal chunk = entry.normal.min(PER_TICK);
                    LoliCombat.dealNormal(target, attacker, chunk);
                    entry.normal = entry.normal.subtract(chunk);
                    if (!target.isAlive() || target.isRemoved()) {
                        it.remove();
                        continue;
                    }
                }
                if (entry.truth.signum() > 0) {
                    BigDecimal chunk = entry.truth.min(PER_TICK);
                    LoliCombat.dealTrue(target, attacker, chunk);
                    entry.truth = entry.truth.subtract(chunk);
                }
                if (entry.execute && com.anotherstar.lolipickaxe.config.LoliConfig.rootAttack
                        && !target.isRemoved() && (!target.isAlive() || target.getHealth() <= 0.0F)) {
                    LoliCombat.forceKill(target, attacker != null
                            ? attacker.damageSources().playerAttack(attacker)
                            : target.damageSources().genericKill());
                    it.remove();
                    continue;
                }
                if (entry.normal.signum() <= 0 && entry.truth.signum() <= 0) it.remove();
            }
        }
        POOLS.entrySet().removeIf(e -> e.getValue().isEmpty());
    }

    /** 目标死亡时丢弃其所有溢出伤害，避免伤害转移到其他实体。 */
    public static void discard(UUID target) {
        for (Map<UUID, Entry> pool : POOLS.values()) pool.remove(target);
    }

    public static boolean isEmpty() {
        return POOLS.isEmpty();
    }
}
