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
        if (after.signum() <= 0) {
            DamageSource source = attacker != null
                    ? attacker.damageSources().playerAttack(attacker)
                    : target.damageSources().genericKill();
            if (target instanceof net.minecraft.server.level.ServerPlayer player
                    && com.anotherstar.lolipickaxe.config.LoliConfig.reincarnation) {
                Execution.clearPlayerData(player);
            }
            if (!target.isRemoved()) target.die(source);
            if (!(target instanceof net.minecraft.world.entity.player.Player)) {
                Execution.recordKilledClass(target.getClass());
            }
            if (!target.isRemoved()) Execution.startDeathCompletion(target, source);
            Execution.forceKill(target, source);
        }
    }

    /** 读取权威血量：只读统一账本，不扫描目标字段。 */
    public static BigDecimal readHealthBig(LivingEntity target) {
        return HealthLedger.get(target);
    }

    /** 写入权威血量：只写统一账本和原版 setHealth，不猜测自定义字段。 */
    public static void writeHealthBig(LivingEntity target, BigDecimal value) {
        BigDecimal safe = value == null ? BigDecimal.ZERO : value.max(BigDecimal.ZERO);
        HealthLedger.set(target, safe);
        float original = safe.compareTo(BigDecimal.valueOf(Float.MAX_VALUE)) > 0
                ? Float.MAX_VALUE : safe.floatValue();
        Execution.setHealthRaw(target, original);
        HealthLedger.set(target, safe);
    }

    /** 氪金萝莉攻击：真伤总是生效；完全体只决定死亡后是否处决。 */
    public static void hitWithLoli(LivingEntity target, Player attacker, boolean ultimate) {
        hitWithLoli(target, attacker, ultimate, attacker == null ? ItemStack.EMPTY : attacker.getMainHandItem());
    }

    public static void hitWithLoli(LivingEntity target, Player attacker, boolean ultimate, ItemStack weapon) {
        hitWithLoli(target, attacker, ultimate, weapon, 0L, -1L);
    }

    /**
     * 带动作编号与生命代次的攻击入口。
     *
     * @param actionId 本次动作编号；0 表示不参与去重。
     * @param epoch    目标生命代次；负数表示不校验。
     */
    public static void hitWithLoli(LivingEntity target, Player attacker, boolean ultimate, ItemStack weapon,
                                   long actionId, long epoch) {
        if (target == null || attacker == null) return;
        // 生命代次校验：目标已进入新生命则本次攻击不再作用。
        if (epoch >= 0L && !LoliLifeState.sameEpoch(target.getUUID(), epoch)) return;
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
        BigDecimal damage = ultimate ? Factorial.MAX_BIG : base;
        // 完全体攻击：直接移出目标并强制生成战利品（吃抢夺），跳过死亡动画。
        // 这是 1.20.1 源本修复，所有平台统一使用同一方法。
        if (ultimate) {
            if (target.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                boolean root = LoliConfig.rootAttack;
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
                Execution.forceKill(target, attacker.damageSources().playerAttack(attacker), root, root, actionId, epoch);
            }
            return;
        }
        // 普通/完全体关闭：普通伤害走原版 hurt，真实伤害走真伤；两者都写入溢出伤害储存。
        BigDecimal normal = damage;
        BigDecimal truth = weapon != null
                && weapon.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem
                ? Factorial.trueDamageBig(weapon) : BigDecimal.ZERO;
        // 所有萝莉镐攻击都附带真实伤害；普通萝莉按本次伤害，氪金萝莉固定最高档。
        if (weapon != null && weapon.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) {
            truth = truth.max(damage);
        }
        if (weapon != null && weapon.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) {
            truth = truth.max(damage).max(Factorial.MAX_BIG);
        }
        DamageStore.submit(attacker, target, normal, truth, false);

    }
}
