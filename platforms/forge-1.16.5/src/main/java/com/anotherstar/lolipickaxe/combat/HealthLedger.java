package com.anotherstar.lolipickaxe.combat;

import net.minecraft.world.entity.LivingEntity;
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
        return Float.isFinite(health) && health >= 0.0F ? BigDecimal.valueOf(health) : BigDecimal.ZERO;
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
