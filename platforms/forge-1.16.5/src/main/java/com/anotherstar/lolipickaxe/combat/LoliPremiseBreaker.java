package com.anotherstar.lolipickaxe.combat;

import net.minecraft.entity.LivingEntity;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

/**
 * 前提拆解（1.16.5）：系统性解除「防御成立所依赖的前提」。
 *
 * <p>无条件解除：无敌帧与无敌标记、伤害吸收、免死标记与图腾、
 * 复活计数、抗性效果、攻击冷却。</p>
 */
public final class LoliPremiseBreaker {

    private LoliPremiseBreaker() {}

    public static int breakAll(LivingEntity target) {
        if (target == null || target.world.isRemote) return 0;
        int broken = 0;
        broken += breakInvulnerability(target);
        broken += breakAbsorption(target);
        broken += breakDeathPrevention(target);
        broken += breakRevival(target);
        broken += breakResistance(target);
        broken += breakCooldown(target);
        broken += breakEffectResistance(target);
        return broken;
    }

    private static int breakInvulnerability(LivingEntity target) {
        int broken = 0;
        try {
            if (target.hurtResistantTime != 0) {
                target.hurtResistantTime = 0;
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

    private static int breakDeathPrevention(LivingEntity target) {
        int broken = 0;
        try {
            for (EquipmentSlotType slot : new EquipmentSlotType[]{
                    EquipmentSlotType.MAINHAND, EquipmentSlotType.OFFHAND}) {
                ItemStack held = target.getItemStackFromSlot(slot);
                if (!held.isEmpty() && held.getItem() == Items.TOTEM_OF_UNDYING) {
                    target.setItemStackToSlot(slot, ItemStack.EMPTY);
                    broken++;
                }
            }
        } catch (Throwable ignored) {
        }
        for (Field field : allFields(target.getClass())) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            if (field.getType() != boolean.class) continue;
            try {
                field.setAccessible(true);
                if (!field.getBoolean(target)) continue;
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

    private static int breakResistance(LivingEntity target) {
        try {
            target.clearActivePotions();
            return 1;
        } catch (Throwable ignored) {
        }
        return 0;
    }

    private static int breakCooldown(LivingEntity target) {
        try {
            Field field = findField(target.getClass(), "attackCooldown");
            if (field != null && field.getType() == int.class) {
                field.setAccessible(true);
                field.setInt(target, 0);
                return 1;
            }
        } catch (Throwable ignored) {
        }
        return 0;
    }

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
