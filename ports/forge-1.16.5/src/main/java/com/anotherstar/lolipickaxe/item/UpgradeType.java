package com.anotherstar.lolipickaxe.item;

/**
 * 升级类型枚举。字段与数值严格保留主工程定义，供核心层换算使用。
 * 1.16.5 移植阶段只保留 nbtKey / maxLevel 等纯数据，物品查询用不到，故做最小 stub。
 */
public enum UpgradeType {

    COAL("LoliDodge", 10, "LoliDodge", "loli_coal_addon"),
    IRON("LoliDiggingSpeed", 10, "LoliDiggingSpeed", "loli_iron_addon"),
    GOLD("LoliAttackDamage", 7, "LoliAttackDamage", "loli_gold_addon"),
    REDSTONE("LoliAttackSpeed", 4, "LoliAttackSpeed", "loli_redstone_addon"),
    LAPIS("LoliFortuneLevel", 6, "LoliFortuneLevel", "loli_lapis_addon"),
    DIAMOND("LoliDiggingLevel", 6, "LoliDiggingLevel", "loli_diamond_addon"),
    EMERALD("LoliDiggingRange", 5, "LoliDiggingRange", "loli_emerald_addon"),
    OBSIDIAN("LoliAntiInjury", 10, "LoliAntiInjury", "loli_obsidian_addon"),
    GLOW("LoliBuff", 3, "LoliBuff", "loli_glow_addon"),
    QUARTZ("LoliHitRange", 3, "LoliHitRange", "loli_quartz_addon"),
    NETHER_STAR("LoliBackpackPage", 5, "LoliBackpackPage", "loli_nether_star_addon"),
    AUTO_FURNACE("LoliAutoFurnace", 1, "LoliAutoFurnace", "loli_auto_furnace_addon"),
    FLY("LoliFly", 1, "LoliFly", "loli_fly_addon"),
    ENTITY_SOUL("LoliEntitySoul", 7, "LoliEntitySoul", "loli_entity_soul_addon"),
    FACTORIAL("LoliFactorial", 6, "LoliFactorial", "loli_netherite_addon");

    public final String nbtKey;
    public final int maxLevel;
    public final String nameKey;
    public final String itemName;

    UpgradeType(String nbtKey, int maxLevel, String nameKey, String itemName) {
        this.nbtKey = nbtKey;
        this.maxLevel = maxLevel;
        this.nameKey = nameKey;
        this.itemName = itemName;
    }

    /** 1.16.5 阶段没有物品注册，返回空气；保留签名以便未来接回注册表。 */
    public net.minecraft.item.Item item() {
        return net.minecraft.item.Items.AIR;
    }

    /** 保留签名；在物品注册接入前始终返回空堆叠。 */
    public net.minecraft.item.ItemStack stack(int tier) {
        return net.minecraft.item.ItemStack.EMPTY;
    }
}
