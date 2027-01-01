package com.anotherstar.lolipickaxe.combat;

import net.minecraft.entity.LivingEntity;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 单一权威血量账本：萝莉攻击的伤害/治疗只读写这里，不再猜测目标内部字段。 */
public final class HealthLedger {
    private static final ConcurrentHashMap<UUID, BigDecimal> VALUES = new ConcurrentHashMap<>();

    private HealthLedger() {}

    public static BigDecimal get(LivingEntity entity) {
        if (entity == null) return BigDecimal.ZERO;
        BigDecimal value = VALUES.get(entity.getUniqueID());
        if (value != null) return value;
        float health = entity.getHealth();
        if (Float.isFinite(health) && health > 0.0F) return BigDecimal.valueOf(health);
        float max = entity.getMaxHealth();
        if (Float.isFinite(max) && max > 0.0F) return BigDecimal.valueOf(max);
        // 目标血量读取为 NaN/Infinity/0 时不能当作已死，否则一次真伤都打不进去。
        return com.anotherstar.lolipickaxe.core.Factorial.MAX_BIG;
    }

    public static void set(LivingEntity entity, BigDecimal value) {
        if (entity == null) return;
        VALUES.put(entity.getUniqueID(), value == null ? BigDecimal.ZERO : value.max(BigDecimal.ZERO));
    }

    public static void remove(LivingEntity entity) {
        if (entity != null) VALUES.remove(entity.getUniqueID());
    }

    public static void prune() {
        if (VALUES.size() > 8192) VALUES.clear();
    }
}
