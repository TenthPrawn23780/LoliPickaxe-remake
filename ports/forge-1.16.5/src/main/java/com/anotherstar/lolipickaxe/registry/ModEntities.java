package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EntityClassification;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.fml.RegistryObject;

public class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistry.ENTITY_TYPES, LoliPickaxe.MODID);

    public static final RegistryObject<EntityType<LoliEntity>> LOLI = ENTITIES.register("loli",
            () -> EntityType.Builder.of(LoliEntity::new, EntityClassification.MONSTER)
                    .sized(0.6F, 1.5F)
                    .clientTrackingRange(10)
                    .build(LoliPickaxe.MODID + ":loli"));

    /** 属性注册辅助。 */
    public static final class Attributes {
        public static void register(net.minecraftforge.event.entity.EntityAttributeCreationEvent event) {
            event.put(LOLI.get(), LoliEntity.createAttributes().build());
        }
        private Attributes() {}
    }

    private ModEntities() {}
}
