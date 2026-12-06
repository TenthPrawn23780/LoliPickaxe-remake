package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public class ModEntities {

    public static final Reg<EntityType<LoliEntity>> LOLI = Reg.of(BuiltInRegistries.ENTITY_TYPE, "loli",
            EntityType.Builder.of(LoliEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.5F)
                    .clientTrackingRange(10)
                    // 1.21.4：build(String) → build(ResourceKey<EntityType<?>>)
                    .build(net.minecraft.resources.ResourceKey.create(
                            net.minecraft.core.registries.Registries.ENTITY_TYPE,
                            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(LoliPickaxe.MODID, "loli")));

    public static void bootstrap() {}

    private ModEntities() {}
}
