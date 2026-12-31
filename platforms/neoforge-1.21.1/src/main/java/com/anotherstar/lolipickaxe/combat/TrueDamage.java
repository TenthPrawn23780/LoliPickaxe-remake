package com.anotherstar.lolipickaxe.combat;

import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import com.anotherstar.lolipickaxe.LoliPickaxe;

public final class TrueDamage {

    /* ---------------- 纯真伤 / 普通伤害 / 萝莉攻击入口 ---------------- */

    /** 普通伤害：走原版 hurt，允许护甲/限伤正常削减。 */
    public static void dealNormal(LivingEntity target, Player attacker, BigDecimal amount) {
        if (target == null || amount == null || amount.signum() <= 0) return;
        if (target.level().isClientSide() || target.isRemoved() || Protection.isProtectedExact(target)) return;
        float damage = amount.min(BigDecimal.valueOf(Float.MAX_VALUE)).floatValue();
        if (damage <= 0.0F) return;
        DamageSource source = attacker != null && !attacker.isRemoved()
                ? attacker.damageSources().playerAttack(attacker)
                : target.damageSources().genericKill();
        target.hurt(source, damage);
        if (!(target instanceof net.minecraft.world.entity.player.Player)
                && (target.isRemoved() || !target.isAlive())) {
            Execution.recordKilledClass(target.getClass());
        }
    }

    /** 纯真实伤害：严格扣给定数值，只走正常死亡，不做任何强制抹杀。 */
    public static void dealTrue(LivingEntity target, Player attacker, BigDecimal amount) {
        if (target == null || amount == null || amount.signum() <= 0) return;
        if (target == null || target.level().isClientSide() || target.isRemoved() || Protection.isProtectedExact(target)) return;
        BigDecimal before = readHealthBig(target);
        if (before.signum() <= 0) return;
        BigDecimal actual = amount.min(before);
        BigDecimal after = before.subtract(actual).max(BigDecimal.ZERO);
        target.invulnerableTime = 0;
        target.hurtTime = 0;
        target.setAbsorptionAmount(0.0F);
        if (attacker != null) {
            target.setLastHurtByPlayer(attacker);
            target.setLastHurtByMob(attacker);
        }
        if (after.signum() <= 0) Execution.prepareTargetForKill(target);
        writeHealthBig(target, after);
        // 同一 tick 内补写一次，处理限伤/自定义 setter 截断。
        if (readHealthBig(target).compareTo(after.add(BigDecimal.valueOf(0.01D))) > 0) {
            writeHealthBig(target, after);
        }
        // 只扣血，然后走原版 die（正常死亡动画/掉落）；不做 finalizeDeath、不强制 remove。
        if (after.signum() <= 0 && !target.isRemoved()) {
            DamageSource source = attacker != null
                    ? attacker.damageSources().playerAttack(attacker)
                    : target.damageSources().genericKill();
            if (target instanceof net.minecraft.server.level.ServerPlayer player
                    && com.anotherstar.lolipickaxe.config.LoliConfig.reincarnation) {
                Execution.clearPlayerData(player);
            }
            target.die(source);
            if (!(target instanceof net.minecraft.world.entity.player.Player)) {
                Execution.recordKilledClass(target.getClass());
            }
            if (!target.isRemoved()) Execution.startDeathCompletion(target, source);
            if (!target.isRemoved() && target.isAlive()) {
                Execution.forceKill(target, source);
            }
        }
    }

    /** 血量字段按类缓存，避免每 tick 反射扫描整条继承链。 */
    private static final java.util.Map<Class<?>, Field[]> HEALTH_FIELDS =
            new java.util.concurrent.ConcurrentHashMap<>();

    private static Field[] healthFields(Class<?> type) {
        return HEALTH_FIELDS.computeIfAbsent(type, t -> {
            java.util.List<Field> list = new java.util.ArrayList<>(2);
            for (Field field : t.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) continue;
                if (field.getType() != double.class && field.getType() != float.class) continue;
                String name = field.getName().toLowerCase(java.util.Locale.ROOT);
                if (name.contains("max")) continue;
                if (!(name.contains("health") || name.contains("healt") || name.contains("hp")
                        || name.contains("life"))) continue;
                try {
                    field.setAccessible(true);
                } catch (Throwable ignored) {
                    continue;
                }
                list.add(field);
            }
            return list.toArray(new Field[0]);
        });
    }

    /** 读取权威血量；自定义 double 血量超出 float 范围时从字段读取。 */
    public static BigDecimal readHealthBig(LivingEntity target) {
        float health = target.getHealth();
        BigDecimal best = Float.isFinite(health) && health >= 0.0F ? BigDecimal.valueOf(health) : null;
        Class<?> type = target.getClass();
        while (type != null && type != Object.class) {
            for (Field field : healthFields(type)) {
                try {
                    double value = field.getType() == double.class ? field.getDouble(target)
                            : field.getFloat(target);
                    if (Double.isFinite(value) && value >= 0.0D) {
                        BigDecimal candidate = BigDecimal.valueOf(value);
                        if (best == null || candidate.compareTo(best) > 0) best = candidate;
                    }
                } catch (Throwable ignored) {
                }
            }
            type = type.getSuperclass();
        }
        return best != null ? best : BigDecimal.valueOf(Double.MAX_VALUE);
    }

    /**
     * 写入权威血量。
     * 原版血量是 float，直接把 >3.4e38 的 BigDecimal 写进 setHealth 会变 Infinity，
     * 之后 readHealthBig 读到无穷大，表现为“完全打不动”。
     * 因此原版/同步数据最多写 Float.MAX_VALUE；更大余额由溢出池继续结算。
     */
    public static void writeHealthBig(LivingEntity target, BigDecimal value) {
        BigDecimal safe = value.max(BigDecimal.ZERO);
        if (safe.compareTo(BigDecimal.valueOf(Float.MAX_VALUE)) > 0) {
            // 原版 float 只能到 Float.MAX；真实数值继续写入自定义 double 字段，不做上限截断。
            Execution.setHealthRaw(target, Float.MAX_VALUE);
            Execution.forceCustomHealthBig(target, safe);
            return;
        }
        Execution.setHealthRaw(target, safe.floatValue());
    }

    /** 氪金萝莉攻击：真伤总是生效；完全体只决定死亡后是否处决。 */
    public static void hitWithLoli(LivingEntity target, Player attacker, boolean ultimate) {
        hitWithLoli(target, attacker, ultimate, attacker == null ? ItemStack.EMPTY : attacker.getMainHandItem());
    }

    public static void hitWithLoli(LivingEntity target, Player attacker, boolean ultimate, ItemStack weapon) {
        if (target == null || attacker == null) return;
        if (Protection.isProtectedExact(target)) {
            Protection.keepAlive(target);
            return;
        }
        // 普通萝莉直接取物品 NBT 的 BigDecimal 攻击力，避免 double 属性把 1e1000 截到 1e307。
        BigDecimal base;
        if (weapon != null && weapon.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem
                && Factorial.level(weapon) > 0) {
            base = Factorial.attackBig(weapon);
        } else {
            double attack = attacker.getAttributeValue(Attributes.ATTACK_DAMAGE);
            if (!Double.isFinite(attack) || attack <= 0.0D) attack = 1.0D;
            base = BigDecimal.valueOf(Math.min(attack, Factorial.MAX));
        }
        BigDecimal damage = ultimate && LoliConfig.rootAttack ? Factorial.MAX_BIG : base;
        // 完全体攻击：直接移出目标并强制生成战利品（吃抢夺），跳过死亡动画。
        // 这是 1.20.1 源本修复，所有平台统一使用同一方法。
        if (ultimate && LoliConfig.rootAttack) {
            if (target.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                target.setLastHurtByPlayer(attacker);
                Execution.prepareTargetForKill(target);
                if (target instanceof net.minecraft.server.level.ServerPlayer player
                        && com.anotherstar.lolipickaxe.config.LoliConfig.reincarnation) {
                    Execution.clearPlayerData(player);
                }
                ForcedLootDrop.forceDropAndSkipDeathAnim(target, attacker, serverLevel);
                if (!(target instanceof net.minecraft.world.entity.player.Player)) {
                    Execution.recordKilledClass(target.getClass());
                }
                try {
                    int xp = 0;
                    try {
                        xp = (Integer) target.getClass().getMethod("getExperienceReward").invoke(target);
                    } catch (NoSuchMethodException e) {
                        java.lang.reflect.Method m = target.getClass().getMethod("getExperienceReward",
                                net.minecraft.server.level.ServerLevel.class, net.minecraft.world.entity.Entity.class);
                        xp = (Integer) m.invoke(target, serverLevel, attacker);
                    }
                    if (xp > 0) {
                        try {
                            java.lang.reflect.Method award = net.minecraft.world.entity.ExperienceOrb.class.getMethod("award",
                                    net.minecraft.server.level.ServerLevel.class, net.minecraft.world.phys.Vec3.class, int.class);
                            award.invoke(null, serverLevel, target.position(), xp);
                        } catch (Throwable ignored) {
                        }
                    }
                } catch (Throwable ignored) {
                }
                if (!target.isRemoved()) target.remove(net.minecraft.world.entity.Entity.RemovalReason.KILLED);
                if (!target.isRemoved()) target.discard();
                if (!target.isRemoved()) target.setRemoved(net.minecraft.world.entity.Entity.RemovalReason.KILLED);
                if (!target.isRemoved()) Execution.forceRemovedFields(target);
                Execution.forceRemoveFromLevel(target);
            }
            return;
        }
        // 普通/完全体关闭：普通伤害走原版 hurt，真实伤害走真伤；两者都写入溢出伤害储存。
        BigDecimal normal = damage;
        BigDecimal truth = weapon != null
                && weapon.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem
                ? Factorial.trueDamageBig(weapon) : BigDecimal.ZERO;
        // 氪金萝莉关闭完全体时也必须走真实伤害；普通萝莉则叠加阶乘真伤。
        if (weapon != null && weapon.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) {
            truth = truth.max(damage);
        }
        DamageStore.submit(attacker, target, normal, truth, false);

    }
}
