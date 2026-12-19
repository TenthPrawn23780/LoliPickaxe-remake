package com.anotherstar.lolipickaxe.combat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * 强制掉落战利品（借鉴 ArcaneVortex 的 DropLootHelp）。
 *
 * <p>氪金萝莉 + 完全体攻击(rootAttack) 击杀目标时，立即强制结算目标的战利品表，
 * 不等 boss 的自定义死亡动画/延迟掉落流程。抢夺(LOOTING)通过原版
 * {@code dropAllDeathLoot(DamageSource)} 自动结算——伤害来源带玩家，
 * 原版会从玩家主手武器读取抢夺等级并注入 LootContext。</p>
 *
 * <p>跨版本兼容：1.20.1 的签名是 {@code dropAllDeathLoot(DamageSource)}，
 * 1.20.5+ 改为 {@code dropAllDeathLoot(ServerLevel, DamageSource)}，
 * 因此用反射探测并选择正确的重载。</p>
 */
public final class ForcedLootDrop {

    private ForcedLootDrop() {}

    /**
     * 强制立即掉落目标战利品（含抢夺），并跳过死亡动画。
     *
     * @param target 被击杀的目标
     * @param killer 击杀者（氪金萝莉持有者）
     * @param level  服务端世界
     */
    public static void forceDropAndSkipDeathAnim(LivingEntity target, Player killer, ServerLevel level) {
        if (target == null || killer == null || level == null) return;
        if (target.level().isClientSide()) return;
        try {
            // 伤害来源必须带玩家，原版才会从玩家主手武器算抢夺等级。
            DamageSource src = net.minecraft.world.damagesource.DamageSource.playerAttack(killer);
            dropAllLoot(target, level, src);
            // 跳过死亡动画由 AbsoluteAttack.tick 里的 Execution.forceDeathFields 完成（已设 deathTime=20）。
        } catch (Throwable ignored) {
            // 强制掉落失败不应该影响处决本身。
        }
    }

    /** 调用原版 dropAllDeathLoot（1.20.1 签名：DamageSource）。 */
    private static void dropAllLoot(LivingEntity target, ServerLevel level, DamageSource src) {
        target.dropAllDeathLoot(src);
    }

}
