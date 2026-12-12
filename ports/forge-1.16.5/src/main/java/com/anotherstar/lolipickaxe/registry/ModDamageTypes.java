package com.anotherstar.lolipickaxe.registry;

import net.minecraft.util.registry.Registry;
import net.minecraft.util.RegistryKey;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;

public class ModDamageTypes {

    public static final RegistryKey<DamageType> LOLI = key("loli");
    public static final RegistryKey<DamageType> LOLI_AREA = key("loli_area");
    public static final RegistryKey<DamageType> LOLI_KILL = key("loli_kill");

    private static RegistryKey<DamageType> key(String name) {
        return RegistryKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(com.anotherstar.lolipickaxe.api.Constants.MODID, name));
    }

    private ModDamageTypes() {}
}
