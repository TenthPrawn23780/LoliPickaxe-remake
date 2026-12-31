package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;

public class ModDamageTypes {

    public static final ResourceKey<DamageType> LOLI = key("loli");
    public static final ResourceKey<DamageType> LOLI_AREA = key("loli_area");
    public static final ResourceKey<DamageType> LOLI_KILL = key("loli_kill");

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(LoliPickaxe.MODID, name));
    }

    private ModDamageTypes() {}
}
