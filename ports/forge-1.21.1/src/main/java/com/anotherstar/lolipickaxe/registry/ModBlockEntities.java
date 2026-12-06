package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModBlockEntities {

    // 1.21.1：ForgeRegistries.BLOCK_ENTITY_TYPES -> Registries.BLOCK_ENTITY_TYPES
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPES, Constants.MODID);

    public static final RegistryObject<BlockEntityType<com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity>> STORAGE_LINK =
            BLOCK_ENTITIES.register("storage_link", () -> BlockEntityType.Builder
                    .of(com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity::new, ModBlocks.STORAGE_LINK.get())
                    // 1.21.1：BlockEntityType.Builder.build() 不再接受 Type<?> 参数。
                    .build());

    private ModBlockEntities() {}
}
