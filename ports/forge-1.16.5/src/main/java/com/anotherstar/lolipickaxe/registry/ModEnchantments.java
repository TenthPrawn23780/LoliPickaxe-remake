package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEnchantments {

    public static final DeferredRegister<Enchantment> ENCHANTMENTS =
            DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, LoliPickaxe.MODID);

    public static final RegistryObject<Enchantment> AUTO_FURNACE = ENCHANTMENTS.register("auto_furnace",
            AutoFurnaceEnchantment::new);

    /** 自动熔炼附魔。 */
    public static class AutoFurnaceEnchantment extends Enchantment {
        public AutoFurnaceEnchantment() {
            super(Rarity.RARE, EnchantmentCategory.DIGGER, new EquipmentSlot[]{EquipmentSlot.MAINHAND});
        }

        @Override public int getMaxLevel() { return 1; }
        @Override public boolean isTreasureOnly() { return true; }
        @Override public boolean isCurse() { return false; }
    }

    private ModEnchantments() {}
}
