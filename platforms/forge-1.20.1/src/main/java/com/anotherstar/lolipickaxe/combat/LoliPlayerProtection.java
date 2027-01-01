package com.anotherstar.lolipickaxe.combat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 分级保护：按保护等级查曲线，决定减伤/免疫概率。
 *
 * <p>等级来自装备/持有情况，不识别任何模组身份。</p>
 */
public final class LoliPlayerProtection {

    private LoliPlayerProtection() {}

    /** 等级表：0~3，对应减伤与免疫概率。 */
    private static final float[] LEVEL = {0.0F, 0.1F, 0.5F, 1.0F, 1.5F, 2.0F, 2.5F, 3.0F};
    private static final float[] REDUCTION = {0.0F, 0.02F, 0.1F, 0.99F, 0.995F, 0.999F, 0.9999F, 1.0F};
    private static final float[] IMMUNITY = {0.0F, 0.002F, 0.01F, 0.99F, 0.995F, 0.999F, 0.9999F, 1.0F};

    private static final Map<UUID, Float> LEVELS = new ConcurrentHashMap<UUID, Float>();
    private static final int MAX_ENTRIES = 4096;

    /** 写入保护等级（夹取到 0~3）。 */
    public static void set(UUID id, float level) {
        if (id == null) return;
        if (LEVELS.size() > MAX_ENTRIES) LEVELS.clear();
        float clamped = Math.max(0.0F, Math.min(3.0F, Float.isFinite(level) ? level : 0.0F));
        LEVELS.put(id, clamped);
    }

    public static float level(UUID id) {
        if (id == null) return 0.0F;
        Float v = LEVELS.get(id);
        return v == null ? 0.0F : v;
    }

    /** 减伤比例 0~1。 */
    public static float reduction(float level) {
        return interpolate(REDUCTION, level);
    }

    /** 免疫概率 0~1。 */
    public static float immunity(float level) {
        return interpolate(IMMUNITY, level);
    }

    public static float damageMultiplier(float level) {
        return 1.0F - reduction(level);
    }

    /** 按等级掷骰：是否免疫这次攻击。 */
    public static boolean roll(float level) {
        if (level <= 0.0F) return false;
        if (level >= 2.9999F) return true;
        return Math.random() < immunity(level);
    }

    /** 阈值判断：等级是否足以拦截该类攻击。 */
    public static boolean block(UUID id, float threshold) {
        float lv = level(id);
        if (lv <= 0.0F) return false;
        return lv + 1e-4F >= threshold && roll(lv);
    }

    public static void forget(UUID id) {
        if (id != null) LEVELS.remove(id);
    }

    public static void prune() {
        if (LEVELS.size() > MAX_ENTRIES) LEVELS.clear();
    }

    private static float interpolate(float[] table, float level) {
        if (level <= LEVEL[0]) return table[0];
        if (level >= LEVEL[LEVEL.length - 1]) return table[table.length - 1];
        for (int i = 1; i < LEVEL.length; i++) {
            if (level <= LEVEL[i]) {
                float t = (level - LEVEL[i - 1]) / (LEVEL[i] - LEVEL[i - 1]);
                return table[i - 1] + (table[i] - table[i - 1]) * t;
            }
        }
        return table[table.length - 1];
    }
}
