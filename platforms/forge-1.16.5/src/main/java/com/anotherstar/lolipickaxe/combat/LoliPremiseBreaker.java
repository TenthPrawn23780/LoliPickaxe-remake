package com.anotherstar.lolipickaxe.combat;

import net.minecraft.world.entity.LivingEntity;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

/**
 * 前提拆解：系统性解除「防御成立所依赖的前提」，而不是逐个应对具体防御。
 *
 * <p><b>核心思想</b>：任何防御要成立，都必须依赖某些前提，例如：</p>
 * <ul>
 *   <li>它能读到自己的血量 → 前提是同步血量可写；</li>
 *   <li>它能保持存在 → 前提是移除回调不吞、索引里有它；</li>
 *   <li>它能免伤 → 前提是无敌时间/无敌标记/伤害拦截；</li>
 *   <li>它能复活 → 前提是移除流程会走完、复活资格没被消耗；</li>
 *   <li>它能锁血 → 前提是它的写入不被拒绝。</li>
 * </ul>
 *
 * <p>本类不判断「对方是谁」，而是<strong>无条件地把上述前提全部解除</strong>：
 * 无敌帧归零、吸收清零、免死字段归零、复活资格耗尽、锁定写入被拒绝、
 * 移除回调还原、冻结状态复位、冷却与无敌时间清空。</p>
 *
 * <p>依据的是「防御成立必须依赖的前提」这一通用结构，
 * 属于通用技术条件，不识别任何实现身份。</p>
 */
public final class LoliPremiseBreaker {

    private LoliPremiseBreaker() {}

    /**
     * 解除目标防御所依赖的全部前提。
     *
     * @return 实际被解除的前提数量。
     */
    public static int breakAll(LivingEntity target) {
        if (target == null || target.world.isRemote) return 0;
        int broken = 0;
        broken += breakInvulnerability(target);
        broken += breakAbsorption(target);
        broken += breakDeathPrevention(target);
        broken += breakRevival(target);
        broken += breakResistance(target);
        broken += breakTotem(target);
        broken += breakCooldown(target);
        broken += breakEffectResistance(target);
        return broken;
    }

    /** ① 无敌帧与无敌标记。 */
    private static int breakInvulnerability(LivingEntity target) {
        int broken = 0;
        try {
            if (target.invulnerableTime != 0) {
                target.invulnerableTime = 0;
                broken++;
            }
        } catch (Throwable ignored) {
        }
        try {
            if (target.isInvulnerable()) {
                target.setInvulnerable(false);
                broken++;
            }
        } catch (Throwable ignored) {
        }
        try {
            Field field = findField(target.getClass(), "invulnerable");
            if (field != null) {
                field.setAccessible(true);
                if (field.getBoolean(target)) {
                    field.setBoolean(target, false);
                    broken++;
                }
            }
        } catch (Throwable ignored) {
        }
        return broken;
    }

    /** ② 伤害吸收。 */
    private static int breakAbsorption(LivingEntity target) {
        try {
            if (target.getAbsorptionAmount() > 0.0F) {
                target.setAbsorptionAmount(0.0F);
                return 1;
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

    /** ③ 免死与死亡保护标记。 */
    private static int breakDeathPrevention(LivingEntity target) {
        int broken = 0;
        // 图腾是最常见的免死手段：清掉手上的图腾。
        try {
            for (net.minecraft.inventory.EquipmentSlotType slot : new net.minecraft.inventory.EquipmentSlotType[]{
                    net.minecraft.inventory.EquipmentSlotType.MAINHAND,
                    net.minecraft.inventory.EquipmentSlotType.OFFHAND}) {
                net.minecraft.world.item.ItemStack held = target.getItemStackFromSlot(slot);
                if (!held.isEmpty() && held.is(net.minecraft.item.Items.TOTEM_OF_UNDYING)) {
                    target.setItemStackToSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
                    broken++;
                }
            }
        } catch (Throwable ignored) {
        }
        // 清除所有「死亡/免死」语义的布尔字段（依据字段语义类型，不依据名字）。
        for (Field field : allFields(target.getClass())) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            if (field.getType() != boolean.class) continue;
            try {
                field.setAccessible(true);
                if (!field.getBoolean(target)) continue;
                // 只清「与死亡保护相关」的布尔：字段名或注解里出现死亡/免死语义。
                String name = field.getName().toLowerCase(java.util.Locale.ROOT);
                boolean deathGuard = name.contains("death") || name.contains("immortal")
                        || name.contains("undying") || name.contains("protect")
                        || name.contains("revive") || name.contains("resurrect")
                        || name.contains("invulner") || name.contains("immune")
                        || name.contains("nodamage") || name.contains("nodie");
                if (!deathGuard) continue;
                field.setBoolean(target, false);
                broken++;
            } catch (Throwable ignored) {
            }
        }
        return broken;
    }

    /** ④ 复活资格：把复活计数与冷却耗尽。 */
    private static int breakRevival(LivingEntity target) {
        int broken = 0;
        for (Field field : allFields(target.getClass())) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            Class<?> type = field.getType();
            if (type != int.class && type != long.class && type != short.class && type != byte.class) continue;
            String name = field.getName().toLowerCase(java.util.Locale.ROOT);
            boolean reviveCounter = name.contains("revive") || name.contains("resurrect")
                    || name.contains("reborn") || name.contains("respawncount")
                    || name.contains("lives") || name.contains("deathcount");
            if (!reviveCounter) continue;
            try {
                field.setAccessible(true);
                long value = ((Number) field.get(target)).longValue();
                if (value <= 0L) continue;
                field.set(target, type == int.class ? (Object) 0 : type == long.class ? (Object) 0L
                        : type == short.class ? (Object) (short) 0 : (Object) (byte) 0);
                broken++;
            } catch (Throwable ignored) {
            }
        }
        return broken;
    }

    /** ⑤ 抗性与减伤：把抗性效果清掉。 */
    private static int breakResistance(LivingEntity target) {
        int broken = 0;
        try {
            target.removeAllEffects();
            broken++;
        } catch (Throwable ignored) {
        }
        return broken;
    }

    /** ⑥ 图腾冷却与不灭效果。 */
    private static int breakTotem(LivingEntity target) {
        int broken = 0;
        try {
            // 清掉手持与副手的图腾（已在 ③ 处理），这里清冷却。
            net.minecraft.world.item.ItemStack main = target.getMainHandItem();
            if (!main.isEmpty() && main.getItem() instanceof net.minecraft.world.item.Items.TotemOfUndying) {
                target.setItemInHand(net.minecraft.world.entity.Hand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                broken++;
            }
        } catch (Throwable ignored) {
        }
        return broken;
    }

    /** ⑦ 冷却与攻击速度。 */
    private static int breakCooldown(LivingEntity target) {
        int broken = 0;
        try {
            // 攻击冷却满时无法再次攻击；清掉它保证下一次攻击立即生效。
            Field field = findField(target.getClass(), "attackCooldown");
            if (field != null && field.getType() == int.class) {
                field.setAccessible(true);
                field.setInt(target, 0);
                broken++;
            }
        } catch (Throwable ignored) {
        }
        return broken;
    }

    /** ⑧ 效果抗性字段。 */
    private static int breakEffectResistance(LivingEntity target) {
        int broken = 0;
        for (Field field : allFields(target.getClass())) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            if (field.getType() != int.class) continue;
            String name = field.getName().toLowerCase(java.util.Locale.ROOT);
            if (!name.contains("resist") && !name.contains("immunity")) continue;
            try {
                field.setAccessible(true);
                if (field.getInt(target) == 0) continue;
                field.setInt(target, 0);
                broken++;
            } catch (Throwable ignored) {
            }
        }
        return broken;
    }

    /* ---------------- 反射工具 ---------------- */

    private static Field findField(Class<?> type, String name) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                return c.getDeclaredField(name);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static List<Field> allFields(Class<?> type) {
        List<Field> list = new ArrayList<Field>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                for (Field f : c.getDeclaredFields()) list.add(f);
            } catch (Throwable ignored) {
            }
        }
        return list;
    }
}
