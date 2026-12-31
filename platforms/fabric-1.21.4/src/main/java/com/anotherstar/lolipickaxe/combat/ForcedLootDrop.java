package com.anotherstar.lolipickaxe.combat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * 强制掉落战利品（通用强制掉落实现）。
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

    private static final java.util.Map<String, java.util.Optional<java.lang.reflect.Method>> LOOT_METHOD_CACHE =
            new java.util.concurrent.ConcurrentHashMap<>();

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
            target.setLastHurtByPlayer(killer);
            target.setLastHurtByMob(killer);
            DamageSource src = killer.damageSources().playerAttack(killer);
            directLoot(target, level, src);
            // 跳过死亡动画由 AbsoluteAttack.tick 里的 Execution.forceDeathFields 完成（已设 deathTime=20）。
        } catch (Throwable ignored) {
            // 强制掉落失败不应该影响处决本身。
        }
    }

    private static java.lang.reflect.Method lootMethod(String key, String[] names, Class<?>... types) {
        java.util.Optional<java.lang.reflect.Method> cached = LOOT_METHOD_CACHE.get(key);
        if (cached != null) return cached.orElse(null);
        java.lang.reflect.Method found = null;
        for (java.lang.reflect.Method m : LivingEntity.class.getDeclaredMethods()) {
            if (!java.util.Arrays.asList(names).contains(m.getName())) continue;
            if (!java.util.Arrays.equals(m.getParameterTypes(), types)) continue;
            try { m.setAccessible(true); found = m; } catch (Throwable ignored) {}
            break;
        }
        LOOT_METHOD_CACHE.put(key, java.util.Optional.ofNullable(found));
        return found;
    }

    /** 调用原版 dropAllDeathLoot（protected，需反射；双名兼容官方/intermediary 映射）。 */
    private static void directLoot(LivingEntity target, ServerLevel level, DamageSource src) {
        try {
            for (java.lang.reflect.Method m : LivingEntity.class.getDeclaredMethods()) {
                String n = m.getName();
                Class<?>[] pt = m.getParameterTypes();
                if ((n.equals("dropFromLootTable") || n.equals("m_7625_"))
                        && pt.length == 2 && pt[0] == DamageSource.class && pt[1] == boolean.class) {
                    try { m.setAccessible(true); m.invoke(target, src, true); } catch (Throwable ignored) {}
                } else if ((n.equals("dropFromLootTable") || n.equals("m_7625_"))
                        && pt.length == 3 && pt[0] == ServerLevel.class && pt[1] == DamageSource.class && pt[2] == boolean.class) {
                    try { m.setAccessible(true); m.invoke(target, level, src, true); } catch (Throwable ignored) {}
                }
            }
            for (java.lang.reflect.Method m : LivingEntity.class.getDeclaredMethods()) {
                String n = m.getName();
                Class<?>[] pt = m.getParameterTypes();
                if ((n.equals("dropEquipment") || n.equals("m_5907_")) && pt.length == 0) {
                    try { m.setAccessible(true); m.invoke(target); } catch (Throwable ignored) {}
                } else if ((n.equals("dropExperience") || n.equals("m_21226_")) && pt.length == 0) {
                    try { m.setAccessible(true); m.invoke(target); } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {
        }
    }

}
