package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModEntities {

    // 1.21.1：ForgeRegistries.ENTITY_TYPES -> Registries.ENTITY_TYPES
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPES, Constants.MODID);

    public static final RegistryObject<EntityType<com.anotherstar.lolipickaxe.entity.LoliEntity>> LOLI =
            ENTITIES.register("loli", () -> EntityType.Builder
                    .of(com.anotherstar.lolipickaxe.entity.LoliEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.5F)
                    .clientTrackingRange(10)
                    // 1.21.1：build() 参数是 ResourceKey<EntityType<?>>，不再是 String。
                    .build(net.minecraft.resources.ResourceKey.create(Registries.ENTITY_TYPE,
                            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Constants.MODID, "loli"))));

    /** 实体属性注册辅助，供入口 LoliPickaxe 通过 bus.addListener 注册。 */
    public static final class Attributes {
        public static void register(net.minecraftforge.event.entity.EntityAttributeCreationEvent event) {
            event.put(LOLI.get(), com.anotherstar.lolipickaxe.entity.LoliEntity.createAttributes().build());
        }

        private Attributes() {}
    }

    private ModEntities() {}
}
