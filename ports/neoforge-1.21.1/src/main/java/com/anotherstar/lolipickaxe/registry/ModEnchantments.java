package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

public class ModEnchantments {

    // 1.21.1：Registries.ENCHANTMENTS -> Registries.ENCHANTMENTS
    public static final DeferredRegister<Enchantment> ENCHANTMENTS =
            DeferredRegister.create(Registries.ENCHANTMENT, Constants.MODID);

    /**
     * 1.21.1：Enchantment 改为 record，旧的 `extends Enchantment` + (Rarity, Category, Slot[]) 构造器已不存在。
     * 用 Enchantment.definition(supportedItems, minLevel, maxLevel, minCost, maxCost, anvilCost, slots)
     * + Enchantment.enchantment(...).build(id) 重建。
     * 语义对齐原 AutoFurnaceEnchantment：仅镐类（DIGGER/MAINHAND）、1 级、稀有（25/50 费用接近 RARE 档）。
     */
    public static final DeferredHolder<Enchantment, Enchantment> AUTO_FURNACE = ENCHANTMENTS.register("auto_furnace",
            () -> makeEnchantment("auto_furnace"));

    private static Enchantment makeEnchantment(String name) {
        // supportedItems 必须是 HolderSet：用原版镐类标签的具名 HolderSet，
        // 保持与 1.20.1 的 EnchantmentCategory.DIGGER 一致的适用范围。
        HolderSet<net.minecraft.world.item.Item> pickaxes =
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getOrCreateTag(ItemTags.PICKAXES);
        Enchantment.EnchantmentDefinition definition = Enchantment.definition(
                pickaxes,
                1, 1,
                Enchantment.constantCost(25),
                Enchantment.constantCost(50),
                8,
                EquipmentSlotGroup.MAINHAND);
        return Enchantment.enchantment(definition)
                .build(ResourceLocation.fromNamespaceAndPath(Constants.MODID, name));
    }

    // 保留一个静态引用，确保 ItemTags.PICKAXES 在启动期被解析（诊断用，不影响行为）。
    @SuppressWarnings("unused")
    private static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> PICKAXES_TAG = ItemTags.PICKAXES;

    private ModEnchantments() {}
}
