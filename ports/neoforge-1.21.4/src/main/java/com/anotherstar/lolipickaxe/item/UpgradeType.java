package com.anotherstar.lolipickaxe.item;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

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

    UpgradeType(String nbtKey, int maxLevel, String nameKey, String itemName) {
        this.nbtKey = nbtKey;
        this.maxLevel = maxLevel;
        this.nameKey = nameKey;
        this.itemName = itemName;
    }

    public Item item() {
        if (item == null) {
            Item found = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(LoliPickaxe.MODID, itemName)).orElse(Items.AIR);
            // 注册前查询只会拿到空气；这种情况不缓存，避免把空气永久记下来。
            if (found == Items.AIR) return found;
            item = found;
        }
        return item;
    }

    /** damage = 档位 - 1 */
    public ItemStack stack(int tier) {
        ItemStack s = new ItemStack(item());
        int d = Math.max(0, Math.min(tier - 1, maxLevel - 1));
        // 同理：setDamageValue 也会被钳制到 0，必须直接写 DAMAGE 组件。
        s.set(net.minecraft.core.component.DataComponents.DAMAGE, d);
        return s;
    }
}
