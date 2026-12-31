package com.anotherstar.lolipickaxe.api;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * 1.21.1 静态工具类：在没有 Level / BlockEntity 上下文时，给
 * {@code ItemStack.parse/save} 这类需要 {@link HolderLookup.Provider} 的 API
 * 提供原版注册表的只读视图。
 *
 * <p>用内建注册表集合构造 frozen access，物品 id 能正确解析；涉及动态注册表
 * （世界生成等）的调用仍应传入所在世界的 {@code registryAccess()}。</p>
 */
public final class Registries121 {

    private Registries121() {}

    /**
     * 动态注册表访问：1.21 的附魔注册表是数据包驱动的，内置注册表里没有，
     * 直接用它保存带附魔的物品会抛 "Can't access registry minecraft:enchantment"。
     * 服务端启动/客户端进入世界时通过 {@link #set} 换成完整注册表。
     */
    public static volatile RegistryAccess VANILLA =
            RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);

    /** 用服务端/客户端的完整注册表替换内置回退值。 */
    public static void set(RegistryAccess access) {
        if (access != null) VANILLA = access;
    }
}
