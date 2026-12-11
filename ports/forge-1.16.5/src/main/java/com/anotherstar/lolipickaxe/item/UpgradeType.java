package com.anotherstar.lolipickaxe.item;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 升级类型。字段与数值公式严格按实施手册：lv = 级数 - 1。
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
    /** 阶乘集合：3 级 + 1 终极。数值随档位反复「平方后减半」。 */
    FACTORIAL("LoliFactorial", 6, "LoliFactorial", "loli_netherite_addon");

    public final String nbtKey;
    public final int maxLevel;
    public final String nameKey;
    public final String itemName;

    private Item item;

    private UpgradeType(String nbtKey, int maxLevel, String nameKey, String itemName) {
        this.nbtKey = nbtKey;
        this.maxLevel = maxLevel;
        this.nameKey = nameKey;
        this.itemName = itemName;
    }

    /** 1.16.5：物品注册表是 ForgeRegistries.ITEMS，按 id 取不到时返回空气。 */
    public Item item() {
        if (item == null) {
            Item found = ForgeRegistries.ITEMS.getValue(
                    new ResourceLocation(LoliPickaxe.MODID, itemName));
            // 注册前查询只会拿到 null；这种情况不缓存，避免把空气永久记下来。
            if (found == null || found == Items.AIR) return Items.AIR;
            item = found;
        }
        return item;
    }

    /** damage = 档位 - 1 */
    public ItemStack stack(int tier) {
        ItemStack s = new ItemStack(item());
        int d = Math.max(0, Math.min(tier - 1, maxLevel - 1));
        // 1.16.5 的 ItemStack 没有 setDamage 的稳定公共名，直接写原版 NBT 字段 "Damage"。
        s.getOrCreateTag().putInt("Damage", d);
        return s;
    }
}
