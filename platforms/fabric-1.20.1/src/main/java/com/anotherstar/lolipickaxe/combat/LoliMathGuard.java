package com.anotherstar.lolipickaxe.combat;

/**
 * 数学防护：NaN/Infinity 防护 + 吸收值夹取。
 *
 * <p>来源：QED 的伤害溢出修复思路，归普通萝莉使用。</p>
 */
public final class LoliMathGuard {

    private LoliMathGuard() {}

    /** 把非有限值钳成安全值。 */
    public static float sanitize(float value) {
        if (Float.isNaN(value)) return 0.0F;
        if (Float.isInfinite(value)) return value > 0 ? Float.MAX_VALUE : -Float.MAX_VALUE;
        return value;
    }

    /** 伤害值防护：NaN / 非正 → 0。 */
    public static float sanitizeDamage(float damage) {
        if (Float.isNaN(damage) || damage <= 0.0F) return 0.0F;
        if (Float.isInfinite(damage)) return Float.MAX_VALUE;
        return damage;
    }

    /** 吸收值夹取：不允许超过 maxHealth - health。 */
    public static float clampAbsorption(float absorption, float health, float maxHealth) {
        if (Float.isNaN(absorption) || absorption < 0.0F) return 0.0F;
        float room = Math.max(0.0F, maxHealth - health);
        return Math.min(absorption, room);
    }
}
