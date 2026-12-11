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

    // ---- 氪金萝莉功能开关（默认值与 1.20.1 主工程完全一致） ----
    public static boolean loliPickaxeMandatoryDrop = false;
    public static boolean loliPickaxeAutoAccept = true;
    public static boolean loliPickaxeDropItems = true;
    public static boolean loliPickaxeInfiniteBattery = true;
    /** 判死范围半径；0 表示关闭范围判死。 */
    public static int killRange = 128;
    public static boolean blueScreenAttack = false;
    public static boolean exitAttack = false;
    public static boolean failRespondAttack = false;
    public static boolean kickPlayer = false;
    /** 是否在 tooltip 里逐行显示升级加成。 */
    public static boolean tooltipUpgradeLines = true;

    /**
     * 1.16.5 阶段只做内存初始化；完整 54 项配置文件的读写留待配置系统接入。
     * 保留方法以保证主入口的调用形状与 1.20.1 一致。
     */
    public static void load() {
        // 目前所有字段都用静态默认值，无需从磁盘读取。
    }

    private LoliConfig() {}
}
