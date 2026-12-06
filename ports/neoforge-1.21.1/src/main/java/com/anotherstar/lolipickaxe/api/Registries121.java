package com.anotherstar.lolipickaxe.api;

/** 1.21 起 ItemStack 的 NBT 读写与附魔查询需要 RegistryAccess。 */
public final class Registries121 {

    public static final net.minecraft.core.RegistryAccess VANILLA =
            net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(
                    net.minecraft.core.registries.BuiltInRegistries.REGISTRY);

    private Registries121() {}
}
