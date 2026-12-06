package com.anotherstar.lolipickaxe.core;

import com.anotherstar.lolipickaxe.item.UpgradeType;

/**
 * 唯一的「等级 -> 数值」换算入口。级数为 1..maxLevel，内部统一 lv = 级数 - 1。
 */
public final class LoliValues {

    public static final int FLOAT = Integer.MIN_VALUE;

    private LoliValues() {}

    private static int lv(int level) { return Math.max(0, level - 1); }

    /** LoliDodge: (lv+1)/10.0 */
    public static double dodge(int level) { return (lv(level) + 1) / 10.0; }

    /** LoliDiggingSpeed: 4 << lv */
    public static int diggingSpeed(int level) { return 4 << lv(level); }

    /** LoliAttackDamage: 4 + 2^(2^lv) */
    public static double attackDamage(int level) { return 4.0 + Math.pow(2.0, Math.pow(2.0, lv(level))); }

    /** LoliAttackSpeed: 2 << lv */
    public static double attackSpeed(int level) { return 2 << lv(level); }

    /** LoliFortuneLevel: 1 << lv */
    public static int fortune(int level) { return 1 << lv(level); }

    private static final int[] DIGGING_LEVEL = {1, 3, 7, 13, 21, 32};

    /** LoliDiggingLevel: {1,3,7,13,21,32}[lv] */
    public static int diggingLevel(int level) {
        int i = lv(level);
        return i >= 0 && i < DIGGING_LEVEL.length ? DIGGING_LEVEL[i] : 0;
    }

    /** LoliDiggingRange: lv*2+3 */
    public static int diggingRange(int level) { return lv(level) * 2 + 3; }

    /** LoliAntiInjury: (lv+1)/10.0 */
    public static double antiInjury(int level) { return (lv(level) + 1) / 10.0; }

    /** LoliBuff: lv+1 */
    public static int buff(int level) { return lv(level) + 1; }

    /** LoliHitRange: lv*10+6 */
    public static int hitRange(int level) { return lv(level) * 10 + 6; }

    /** LoliBackpackPage: 2 << lv */
    public static int backpackPage(int level) { return 2 << lv(level); }

    /** 统一浮点值（没有浮点语义的返回 0） */
    public static double value(UpgradeType type, int level) {
        if (level <= 0) return 0;
        // 由 switch 表达式降级为传统 switch；每个分支的换算方法与数值完全不变。
        switch (type) {
            case COAL: return dodge(level);
            case IRON: return diggingSpeed(level);
            case GOLD: return attackDamage(level);
            case REDSTONE: return attackSpeed(level);
            case LAPIS: return fortune(level);
            case DIAMOND: return diggingLevel(level);
            case EMERALD: return diggingRange(level);
            case OBSIDIAN: return antiInjury(level);
            case GLOW: return buff(level);
            case QUARTZ: return hitRange(level);
            case NETHER_STAR: return backpackPage(level);
            case AUTO_FURNACE:
            case FLY:
            case ENTITY_SOUL: return 1;
            case FACTORIAL: return level;
            default: throw new IllegalArgumentException("Unknown upgrade type: " + type);
        }
    }

    /** tooltip：浮点能力返回 FLOAT */
    public static int displayInt(UpgradeType type, int level) {
        if (level <= 0) return 0;
        switch (type) {
            case COAL:
            case GOLD:
            case OBSIDIAN: return FLOAT;
            default: return (int) value(type, level);
        }
    }

    public static double displayDouble(UpgradeType type, int level) {
        return level <= 0 ? 0 : value(type, level);
    }

    /** 范围档数：0 = 单格 */
    public static int maxRange(int level) {
        if (level <= 0) return 0;
        return (diggingRange(level) - 1) / 2;
    }
}
