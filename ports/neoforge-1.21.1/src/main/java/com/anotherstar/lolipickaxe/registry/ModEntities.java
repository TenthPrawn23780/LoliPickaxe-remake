package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

public class ModEntities {

    // 1.21.1：Registries.ENTITY_TYPES -> Registries.ENTITY_TYPE（注意单数）
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Constants.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<com.anotherstar.lolipickaxe.entity.LoliEntity>> LOLI =
            ENTITIES.register("loli", () -> EntityType.Builder
                    .of(com.anotherstar.lolipickaxe.entity.LoliEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.5F)
                    .clientTrackingRange(10)
                    // 1.21.1 Forge：EntityType.Builder.build(String) 签名不变（NeoForge 才改成 ResourceKey）。
                    .build(Constants.MODID + ":loli"));

    /** 实体属性注册辅助，供入口 LoliPickaxe 通过 bus.addListener 注册。 */
    public static final class Attributes {
        public static void register(net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event) {
            event.put(LOLI.get(), com.anotherstar.lolipickaxe.entity.LoliEntity.createAttributes().build());
        }

        private Attributes() {}
    }

    private ModEntities() {}
}
