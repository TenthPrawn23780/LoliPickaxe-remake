package com.anotherstar.lolipickaxe.api;

/** 未注入时返回 null，物品能力视为不存在（功能降级，不崩溃）。 */
public final class ItemCapabilitiesHolder {

    private static volatile ItemCapabilities instance;

    private ItemCapabilitiesHolder() {}

    public static void install(ItemCapabilities impl) { instance = impl; }

    public static Object energyProvider(net.minecraft.world.item.ItemStack stack) {
        ItemCapabilities impl = instance;
        return impl == null ? null : impl.energyProvider(stack);
    }
}
