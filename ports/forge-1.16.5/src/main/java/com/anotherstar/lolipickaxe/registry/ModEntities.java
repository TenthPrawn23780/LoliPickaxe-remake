package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.entity.EntityClassification;
import net.minecraft.entity.EntityType;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** 实体注册表。 */
public final class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITIES, LoliPickaxe.MODID);

    /** 萝莉实体：不会被真正击杀（由虚拟引擎兜底）。 */
    public static final RegistryObject<EntityType<LoliEntity>> LOLI = ENTITIES.register("loli",
            () -> EntityType.Builder.<LoliEntity>create(LoliEntity::new, EntityClassification.MONSTER)
                    .size(0.6F, 1.5F)
                    .setTrackingRange(10)
                    .build(new ResourceLocation(LoliPickaxe.MODID, "loli").toString()));

    /** 实体属性注册（1.16.5 是 EntityAttributeCreationEvent）。 */
    public static void registerAttributes(net.minecraftforge.event.entity.EntityAttributeCreationEvent event) {
        // 1.16.5 的 EntityAttributeCreationEvent 需要 AttributeModifierMap，不是 MutableAttribute 构建器。
        event.put(LOLI.get(), LoliEntity.createAttributes().create());
    }

    private ModEntities() {}
}
