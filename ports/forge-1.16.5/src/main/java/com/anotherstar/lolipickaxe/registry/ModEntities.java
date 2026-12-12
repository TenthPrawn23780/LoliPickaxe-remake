package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.entity.EntityClassification;
import net.minecraft.entity.EntityType;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** 实体注册表（1.16.5：ForgeRegistries.ENTITIES + EntityClassification）。 */
public class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITIES, LoliPickaxe.MODID);

    public static final RegistryObject<EntityType<LoliEntity>> LOLI = ENTITIES.register("loli",
            () -> EntityType.Builder.create(LoliEntity::new, EntityClassification.MONSTER)
                    .size(0.6F, 1.5F)
                    .trackingRange(10)
                    .build(new ResourceLocation(LoliPickaxe.MODID, "loli").toString()));

    /**
     * 属性注册（1.16.5 是 {@link EntityAttributeCreationEvent}）。
     * {@code createAttributes()} 返回 {@code AttributeModifierMap.MutableAttribute}，
     * 调用 {@code build()} 得到 {@code AttributeModifierMap}。
     */
    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(LOLI.get(), LoliEntity.createAttributes().create());
    }

    private ModEntities() {}
}
