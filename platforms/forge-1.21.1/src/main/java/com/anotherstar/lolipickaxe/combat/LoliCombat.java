package com.anotherstar.lolipickaxe.combat;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.math.BigDecimal;

/**
 * 战斗门面：保留原有 API，内部转发到 combat 包下的四个模块。
 * - Protection  ：绝对防御 / 减伤 / 持有者判定 / 存活维持
 * - HealthGuard ：写血放行标记 / 递归守卫 / 血量锁
 * - TrueDamage  ：纯真伤 / 普通伤害 / 萝莉攻击入口
 * - Execution   ：完全体处决 / 强制死亡 / 假死清理 / 移除字段
 */
public final class LoliCombat {

    private LoliCombat() {}

    /* ---------------- 保护 ---------------- */

    public static boolean isProtected(LivingEntity entity) {
        return com.anotherstar.lolipickaxe.combat.Protection.isProtected(entity);
    }

    public static boolean isLoliAttackExempt(LivingEntity entity) {
        return com.anotherstar.lolipickaxe.combat.Protection.isLoliAttackExempt(entity);
    }

    public static double injuryReduction(ItemStack pick) {
        return com.anotherstar.lolipickaxe.combat.Protection.injuryReduction(pick);
    }

    public static double injuryReduction(LivingEntity entity) {
        return com.anotherstar.lolipickaxe.combat.Protection.injuryReduction(entity);
    }

    public static boolean isUltimateHolder(Player player) {
        return com.anotherstar.lolipickaxe.combat.Protection.isUltimateHolder(player);
    }

    public static void keepAlive(LivingEntity entity) {
        com.anotherstar.lolipickaxe.combat.Protection.keepAlive(entity);
    }

    /* ---------------- 守卫 ---------------- */

    public static boolean isForceKilling(LivingEntity entity) {
        return com.anotherstar.lolipickaxe.combat.HealthGuard.isForceKilling(entity);
    }

    public static boolean isHealthWriteAllowed() {
        return com.anotherstar.lolipickaxe.combat.HealthGuard.isHealthWriteAllowed();
    }

    public static boolean isResolvingLoliHit() {
        return com.anotherstar.lolipickaxe.combat.HealthGuard.isResolvingLoliHit();
    }

    public static final int KILL_LOCK_TICKS = com.anotherstar.lolipickaxe.combat.HealthGuard.KILL_LOCK_TICKS;

    public static void lockHealth(LivingEntity target, float health, int ticks, DamageSource source) {
        com.anotherstar.lolipickaxe.combat.HealthGuard.lockHealth(target, health, ticks, source);
    }

    public static boolean isHealthLocked(LivingEntity entity) {
        return com.anotherstar.lolipickaxe.combat.HealthGuard.isHealthLocked(entity);
    }

    public static void enforceHealthLock(LivingEntity entity) {
        com.anotherstar.lolipickaxe.combat.HealthGuard.enforceHealthLock(entity);
    }

    /* ---------------- 伤害 ---------------- */

    public static void dealNormal(LivingEntity target, Player attacker, BigDecimal amount) {
        com.anotherstar.lolipickaxe.combat.TrueDamage.dealNormal(target, attacker, amount);
    }

    public static void dealTrue(LivingEntity target, Player attacker, BigDecimal amount) {
        com.anotherstar.lolipickaxe.combat.TrueDamage.dealTrue(target, attacker, amount);
    }

    public static BigDecimal readHealthBig(LivingEntity target) {
        return com.anotherstar.lolipickaxe.combat.TrueDamage.readHealthBig(target);
    }

    public static void writeHealthBig(LivingEntity target, BigDecimal value) {
        com.anotherstar.lolipickaxe.combat.TrueDamage.writeHealthBig(target, value);
    }

    public static void hitWithLoli(LivingEntity target, Player attacker, boolean ultimate) {
        com.anotherstar.lolipickaxe.combat.TrueDamage.hitWithLoli(target, attacker, ultimate);
    }

    public static void hitWithLoli(LivingEntity target, Player attacker, boolean ultimate, ItemStack weapon) {
        com.anotherstar.lolipickaxe.combat.TrueDamage.hitWithLoli(target, attacker, ultimate, weapon);
    }

    /* ---------------- 处决 ---------------- */

    public static DamageSource killSource(DamageSource fallback) {
        return com.anotherstar.lolipickaxe.combat.Execution.killSource(fallback);
    }

    public static void forceKill(LivingEntity target, DamageSource source) {
        com.anotherstar.lolipickaxe.combat.Execution.forceKill(target, source);
    }

    public static void forceKill(Entity target, DamageSource source) {
        com.anotherstar.lolipickaxe.combat.Execution.forceKill(target, source);
    }

    public static void setHealthRaw(LivingEntity target, float health) {
        com.anotherstar.lolipickaxe.combat.Execution.setHealthRaw(target, health);
    }

    public static void finalizeDeath(LivingEntity target, DamageSource source) {
        com.anotherstar.lolipickaxe.combat.Execution.finalizeDeath(target, source);
    }

    public static void forceDeathFields(LivingEntity target) {
        com.anotherstar.lolipickaxe.combat.Execution.forceDeathFields(target);
    }

    public static void forceRemovedFields(Entity target) {
        com.anotherstar.lolipickaxe.combat.Execution.forceRemovedFields(target);
    }

    public static void tickKillQueue() {
        com.anotherstar.lolipickaxe.combat.Execution.tickKillQueue();
    }

    /** 玩家近战入口：在目标自定义 hurt/免疫判定之前直接执行萝莉攻击，避免目标拒绝伤害后事件不触发。 */
    public static boolean handleMeleeAttack(Player attacker, Entity target) {
        return handleMeleeAttack(attacker, target, 0L);
    }

    /**
     * 带动作编号的近战入口。
     *
     * <p>动作编号保证同一次玩家动作只结算一次；生命代次保证旧动作不作用到新生命。</p>
     */
    public static boolean handleMeleeAttack(Player attacker, Entity target, long actionId) {
        if (attacker == null || target == null || attacker.level().isClientSide()) return false;
        if (!(target instanceof LivingEntity)) return false;
        LivingEntity living = (LivingEntity) target;
        if (living == attacker) return false;
        ItemStack weapon = attacker.getMainHandItem();
        if (!(weapon.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return false;
        if (!com.anotherstar.lolipickaxe.core.Factorial.canUse(weapon, attacker)) return false;
        if (Protection.isProtectedExact(living)) return false;
        if (DamageStore.isSettling() || HealthGuard.isResolvingLoliHit() || HealthGuard.isForceKilling(living)) return false;
        boolean ultimate = weapon.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
        long epoch = LoliLifeState.epoch(living.getUUID());
        // 直接判死：完全绕开对方的 hurt / 伤害事件 / 免疫判定链。
        Execution.forceKill(living, attacker.damageSources().playerAttack(attacker), false, false, actionId, epoch);
        if (ultimate) {
            LoliArtifact.onArtifactAttack(living, attacker, actionId);
        }
        // 再走一次真伤结算：确保血量归零、掉落与统计都正常发生。
        if (ultimate) {
            TrueDamage.hitWithLoli(living, attacker, true, weapon, actionId, epoch);
        } else {
            TrueDamage.hitWithLoli(living, attacker, false, weapon, actionId, epoch);
        }
        return true;
    }
}
