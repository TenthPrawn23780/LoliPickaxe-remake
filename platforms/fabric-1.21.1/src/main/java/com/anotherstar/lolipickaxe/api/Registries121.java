package com.anotherstar.lolipickaxe.api;

/**
 * 1.21 起 ItemStack 的 NBT 读写需要 HolderLookup.Provider，
 * 附魔查询需要带 registryOrThrow 的 RegistryAccess。
 *
 * <p>用内置注册表构造一个可用的 RegistryAccess：RegistryAccess.EMPTY 是空注册表，
 * 无法解析物品 id，因此这里从 BuiltInRegistries.REGISTRY 构建。</p>
 */
public final class Registries121 {

    /**
     * 动态注册表访问：1.21 的附魔注册表是数据包驱动的，内置注册表里没有，
     * 直接用它保存带附魔的物品会抛 "Can't access registry minecraft:enchantment"。
     * 服务端启动/客户端进入世界时通过 {@link #set} 换成完整注册表。
     */
    public static volatile net.minecraft.core.RegistryAccess VANILLA =
            net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(
                    net.minecraft.core.registries.BuiltInRegistries.REGISTRY);

    /** 用服务端/客户端的完整注册表替换内置回退值。 */
    public static void set(net.minecraft.core.RegistryAccess access) {
        if (access != null) VANILLA = access;
    }

    private Registries121() {}
}
