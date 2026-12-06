package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.enchantment.Enchantment;

public class ModEnchantments {

    /**
     * 1.21.1：Enchantment 已是 record，旧的 `extends Enchantment` + (Rarity, Category, Slot[])
     * 构造器被移除。用 Enchantment.definition + enchantment(...).build(id) 重建，
     * 语义对齐原 AutoFurnaceEnchantment（仅镐类、1 级、稀有费用、主手）。
     */
    public static final Reg<Enchantment> AUTO_FURNACE = Reg.of(BuiltInRegistries.ENCHANTMENT, "auto_furnace",
            makeEnchantment("auto_furnace"));

    private static Enchantment makeEnchantment(String name) {
        HolderSet<net.minecraft.world.item.Item> pickaxes =
                BuiltInRegistries.ITEM.getOrCreateTag(ItemTags.PICKAXES);
        Enchantment.EnchantmentDefinition definition = Enchantment.definition(
                pickaxes,
                1, 1,
                Enchantment.constantCost(25),
                Enchantment.constantCost(50),
                8,
                EquipmentSlotGroup.MAINHAND);
        return Enchantment.enchantment(definition)
                .build(ResourceLocation.fromNamespaceAndPath(LoliPickaxe.MODID, name));
    }

    public static void bootstrap() {}

    private ModEnchantments() {}
}
