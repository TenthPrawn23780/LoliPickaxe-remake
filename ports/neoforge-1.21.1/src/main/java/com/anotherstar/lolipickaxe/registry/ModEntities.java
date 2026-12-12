package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModEntities {

    // 1.21.1：Registries.ENTITY_TYPE（注意单数）
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Constants.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<com.anotherstar.lolipickaxe.entity.LoliEntity>> LOLI =
            ENTITIES.register("loli", () -> EntityType.Builder
                    .of(com.anotherstar.lolipickaxe.entity.LoliEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.5F)
                    .clientTrackingRange(10)
                    // NeoForge 1.21.1：build 需要 ResourceKey（Forge 才保留 String 重载）。
                    .build(ResourceKey.create(Registries.ENTITY_TYPE,
                            ResourceLocation.fromNamespaceAndPath(Constants.MODID, "loli"))));

    /** 实体属性注册辅助，供入口 LoliPickaxe 通过 mod 总线注册。 */
    public static final class Attributes {
        public static void register(net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event) {
            event.put(LOLI.get(), com.anotherstar.lolipickaxe.entity.LoliEntity.createAttributes().build());
        }

        private Attributes() {}
    }

    private ModEntities() {}
}
