package com.anotherstar.lolipickaxe.config;

/**
 * 1.16.5 最小配置 stub。
 *
 * <p>只保留核心层实际读取的字段及原默认值；完整 54 项配置与 JSON 读写
 * 留待后续接入配置系统。字段名与默认值与主工程一致，保证数值算法行为不变。</p>
 */
public final class LoliConfig {

    /** 单格堆叠上限，核心层用它做堆叠换算。默认 64。 */
    public static int loliPickaxeSlotStackLimit = 64;

    /** 攻击强度开关：默认开启完全体判死。 */
    public static boolean rootAttack = true;

    private LoliConfig() {}
}
