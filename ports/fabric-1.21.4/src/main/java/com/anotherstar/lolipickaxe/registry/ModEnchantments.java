package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * 1.21 起附魔是「数据驱动注册表」（datapack registry），不能在代码里 Registry.register，
 * 必须由数据包 data/lolipickaxe/enchantment/auto_furnace.json 定义。
 *
 * <p>这里只提供按 id 查询的入口，语义与 1.20.1 的自动熔炼附魔一致：
 * 仅镐类、1 级、主手、费用 25/50、铁砧消耗 8。</p>
 */
public final class ModEnchantments {

    private static final ResourceLocation AUTO_FURNACE_ID =
            ResourceLocation.fromNamespaceAndPath(LoliPickaxe.MODID, "auto_furnace");

    /** 附魔由数据包提供，可能为 null（数据包缺失时）。调用方需判空。 */
    public static Enchantment autoFurnace() {
        return com.anotherstar.lolipickaxe.api.Registries121.VANILLA
                .lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOptional(AUTO_FURNACE_ID).orElse(null);
    }

    public static void bootstrap() {}

    private ModEnchantments() {}
}
