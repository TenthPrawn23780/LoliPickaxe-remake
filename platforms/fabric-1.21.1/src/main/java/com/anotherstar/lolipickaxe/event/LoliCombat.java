package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.config.LoliConfig;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 兼容层：旧 Fabric 工程里其它文件直接引用 {@code event.LoliCombat}，
 * 这里保留全部旧 API，并把真正影响攻击/防御强度的操作委托给平台无关的
 * {@link com.anotherstar.lolipickaxe.combat.LoliCombat}，避免保留弱化的旧实现。
 */
public final class LoliCombat {

    private LoliCombat() {}

    public static boolean isProtected(LivingEntity entity) {
        return com.anotherstar.lolipickaxe.combat.LoliCombat.isProtected(entity);
    }

    public static boolean isLoliAttackExempt(LivingEntity entity) {
        return com.anotherstar.lolipickaxe.combat.LoliCombat.isLoliAttackExempt(entity);
    }

    public static double injuryReduction(ItemStack pick) {
        return com.anotherstar.lolipickaxe.combat.LoliCombat.injuryReduction(pick);
    }

    public static double injuryReduction(LivingEntity entity) {
        return com.anotherstar.lolipickaxe.combat.LoliCombat.injuryReduction(entity);
    }

    public static boolean isUltimateHolder(Player player) {
        return com.anotherstar.lolipickaxe.combat.LoliCombat.isUltimateHolder(player);
    }

    public static void keepAlive(LivingEntity entity) {
        com.anotherstar.lolipickaxe.combat.LoliCombat.keepAlive(entity);
    }

    public static boolean isForceKilling(LivingEntity entity) {
        return com.anotherstar.lolipickaxe.combat.LoliCombat.isForceKilling(entity);
    }

    public static boolean isResolvingLoliHit() {
        return com.anotherstar.lolipickaxe.combat.LoliCombat.isResolvingLoliHit();
    }

    public static final int KILL_LOCK_TICKS = com.anotherstar.lolipickaxe.combat.LoliCombat.KILL_LOCK_TICKS;

    public static void lockHealth(LivingEntity target, float health, int ticks, DamageSource source) {
        com.anotherstar.lolipickaxe.combat.LoliCombat.lockHealth(target, health, ticks, source);
    }

    public static boolean isHealthLocked(LivingEntity entity) {
        return com.anotherstar.lolipickaxe.combat.LoliCombat.isHealthLocked(entity);
    }

    public static void enforceHealthLock(LivingEntity entity) {
        com.anotherstar.lolipickaxe.combat.LoliCombat.enforceHealthLock(entity);
    }

    public static void dieByTrueDamage(LivingEntity target, DamageSource source) {
        com.anotherstar.lolipickaxe.combat.LoliCombat.forceKill(target, source);
    }

    public static void forceKill(LivingEntity target, DamageSource source) {
        com.anotherstar.lolipickaxe.combat.LoliCombat.forceKill(target, source);
    }

    public static void forceKill(Entity target, DamageSource source) {
        com.anotherstar.lolipickaxe.combat.LoliCombat.forceKill(target, source);
    }

    public static void tickKillQueue() {
        com.anotherstar.lolipickaxe.combat.LoliCombat.tickKillQueue();
    }
}
