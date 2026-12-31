package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentType;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.item.Rarity;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** 附魔注册表（1.16.5：EnchantmentType + isTreasureEnchantment）。 */
public class ModEnchantments {

    public static final DeferredRegister<Enchantment> ENCHANTMENTS =
            DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, LoliPickaxe.MODID);

    public static final RegistryObject<Enchantment> AUTO_FURNACE = ENCHANTMENTS.register("auto_furnace",
            AutoFurnaceEnchantment::new);

    /** 自动熔炼附魔。 */
    public static class AutoFurnaceEnchantment extends Enchantment {
        public AutoFurnaceEnchantment() {
            super(Rarity.RARE, EnchantmentType.DIGGER, new EquipmentSlotType[]{EquipmentSlotType.MAINHAND});
        }

        @Override public int getMaxLevel() { return 1; }
        @Override public boolean isTreasureEnchantment() { return true; }
        @Override public boolean isCurse() { return false; }
    }

    private ModEnchantments() {}
}
