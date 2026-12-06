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

    /** 含原版注册表的只读视图，用于物品 NBT 读写与按 ResourceKey 查表。 */
    public static final RegistryAccess VANILLA =
            RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
}
