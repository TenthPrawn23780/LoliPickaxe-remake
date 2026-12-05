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
        if (target.level().isClientSide() || target.isRemoved() || Protection.isProtected(target)) return;
        float damage = amount.min(BigDecimal.valueOf(Float.MAX_VALUE)).floatValue();
        if (damage <= 0.0F) return;
        DamageSource source = attacker != null && !attacker.isRemoved()
                ? attacker.damageSources().playerAttack(attacker)
                : target.damageSources().genericKill();
        target.hurt(source, damage);
    }

    /** 纯真实伤害：严格扣给定数值，只走正常死亡，不做任何强制抹杀。 */
    public static void dealTrue(LivingEntity target, Player attacker, BigDecimal amount) {
        if (target == null || amount == null || amount.signum() <= 0) return;
        if (target.level().isClientSide() || target.isRemoved() || Protection.isProtected(target)) return;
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
        writeHealthBig(target, after);
        // 同一 tick 内补写一次，处理限伤/自定义 setter 截断。
        if (readHealthBig(target).compareTo(after.add(BigDecimal.valueOf(0.01D))) > 0) {
            writeHealthBig(target, after);
        }
        if (after.signum() <= 0 && !target.isRemoved()) {
            DamageSource source = attacker != null
                    ? attacker.damageSources().playerAttack(attacker)
                    : target.damageSources().genericKill();
            // 已先写入 0 血，isAlive() 会变成 false；此时必须依据写入前的状态触发死亡。
            target.die(source);
            // 部分锁血/免死实体在 die 后仍存活：写死亡字段并再次判死，仍不做无掉落移除。
            if (!target.isRemoved() && (target.isAlive() || readHealthBig(target).signum() > 0)) {
                Execution.setHealthRaw(target, 0.0F);
                Execution.forceDeathFields(target);
                target.die(source);
            }
            // 假死实体：已经死了但迟迟不被移除，会一直留在客户端显示，并让范围攻击“打不到”。
            // 这里直接补一次正常死亡结算（保留掉落），把它彻底结束掉。
            if (!target.isRemoved() && !target.isAlive()) {
                Execution.finalizeDeath(target, source);
            }
        }
    }

    /** 读取权威血量；自定义 double 血量超出 float 范围时从字段读取。 */
    public static BigDecimal readHealthBig(LivingEntity target) {
        float health = target.getHealth();
        BigDecimal best = Float.isFinite(health) && health >= 0.0F ? BigDecimal.valueOf(health) : null;
        Class<?> type = target.getClass();
        while (type != null && type != Object.class) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) continue;
                String name = field.getName().toLowerCase(java.util.Locale.ROOT);
                if (name.contains("max")) continue;
                if (!(name.contains("health") || name.contains("healt") || name.contains("hp")
                        || name.contains("life"))) continue;
                try {
                    field.setAccessible(true);
                    double value = field.getType() == double.class ? field.getDouble(target)
                            : field.getType() == float.class ? field.getFloat(target) : Double.NaN;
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
        if (Protection.isProtected(target)) {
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
        // 只写入目标 NBT 储存，由 DamageStore 每 tick 结算；完全体标记为死亡后处决。
        com.anotherstar.lolipickaxe.LoliPickaxe.LOGGER.info(
                "[LoliPickaxe] 命中 {} ({})，真实伤害 {}，完全体 {}", target.getName().getString(),
                target.getUUID(), damage, ultimate && LoliConfig.rootAttack);
        DamageStore.submit(attacker, target, BigDecimal.ZERO, damage, ultimate && LoliConfig.rootAttack);
    }
}
