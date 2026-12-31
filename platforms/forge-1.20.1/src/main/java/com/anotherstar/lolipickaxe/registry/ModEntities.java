package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, LoliPickaxe.MODID);

    public static final RegistryObject<EntityType<LoliEntity>> LOLI = ENTITIES.register("loli",
            () -> EntityType.Builder.of(LoliEntity::new, MobCategory.MONSTER)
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
