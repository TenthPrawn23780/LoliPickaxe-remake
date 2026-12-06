package com.anotherstar.lolipickaxe.api;

/**
 * 1.21 起 ItemStack 的 NBT 读写需要 HolderLookup.Provider，
 * 附魔查询需要带 registryOrThrow 的 RegistryAccess。
 *
 * <p>用内置注册表构造一个可用的 RegistryAccess：RegistryAccess.EMPTY 是空注册表，
 * 无法解析物品 id，因此这里从 BuiltInRegistries.REGISTRY 构建。</p>
 */
public final class Registries121 {

    public static final net.minecraft.core.RegistryAccess VANILLA =
            net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(
                    net.minecraft.core.registries.BuiltInRegistries.REGISTRY);

    private Registries121() {}
}
