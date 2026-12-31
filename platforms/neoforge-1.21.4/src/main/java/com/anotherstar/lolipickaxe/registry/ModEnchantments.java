package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * 自动熔炼附魔。
 *
 * <p>1.21 起附魔是「数据驱动注册表」（datapack registry），条目由
 * {@code data/lolipickaxe/enchantment/auto_furnace.json} 定义，不再在代码里注册。
 * 这里只提供按 id 查询的入口，语义与原版 AutoFurnaceEnchantment 一致：
 * 仅镐类、1 级、主手、费用 25/50、铁砧消耗 8。</p>
 */
public final class ModEnchantments {

    private static final ResourceLocation AUTO_FURNACE_ID =
            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "auto_furnace");

    /** 附魔由数据包提供，可能为 null（数据包缺失时）。调用方需判空。 */
    public static Enchantment autoFurnace() {
        return com.anotherstar.lolipickaxe.api.Registries121.VANILLA
                .lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOptional(AUTO_FURNACE_ID).orElse(null);
    }

    private ModEnchantments() {}
}
