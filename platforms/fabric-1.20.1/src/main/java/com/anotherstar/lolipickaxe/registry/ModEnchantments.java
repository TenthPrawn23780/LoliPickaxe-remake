package com.anotherstar.lolipickaxe.registry;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

public class ModEnchantments {

    public static final Reg<Enchantment> AUTO_FURNACE = Reg.of(BuiltInRegistries.ENCHANTMENT, "auto_furnace",
            new AutoFurnaceEnchantment());

    /** 自动熔炼附魔。 */
    public static class AutoFurnaceEnchantment extends Enchantment {
        public AutoFurnaceEnchantment() {
            super(Rarity.RARE, EnchantmentCategory.DIGGER, new EquipmentSlot[]{EquipmentSlot.MAINHAND});
        }

        @Override public int getMaxLevel() { return 1; }
        @Override public boolean isTreasureOnly() { return true; }
        @Override public boolean isCurse() { return false; }
    }

    public static void bootstrap() {}

    private ModEnchantments() {}
}
