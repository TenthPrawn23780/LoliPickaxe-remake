package com.anotherstar.lolipickaxe.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;

public class ModDamageTypes {

    public static final ResourceKey<DamageType> LOLI = key("loli");
    public static final ResourceKey<DamageType> LOLI_AREA = key("loli_area");
    public static final ResourceKey<DamageType> LOLI_KILL = key("loli_kill");

    private static ResourceKey<DamageType> key(String name) {
        // 1.21.1：ResourceLocation 公共构造器已移除，必须用 fromNamespaceAndPath。
        // 资源路径保持与主工程 1.20.1 完全一致（战斗强度与数据兼容都依赖这些 key）。
        return ResourceKey.create(Registries.DAMAGE_TYPE,
                ResourceLocation.fromNamespaceAndPath(com.anotherstar.lolipickaxe.api.Constants.MODID, name));
    }

    private ModDamageTypes() {}
}
