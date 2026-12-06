package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

public class ModBlockEntities {

    // 1.21.1：Registries.BLOCK_ENTITY_TYPES -> Registries.BLOCK_ENTITY_TYPE（注意单数）
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Constants.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity>> STORAGE_LINK =
            BLOCK_ENTITIES.register("storage_link", () -> BlockEntityType.Builder
                    .<com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity>of(com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity::new, ModBlocks.STORAGE_LINK.get())
                    // 1.21.1：仍需要传 DataFixer 类型参数（传 null，与主工程一致）。
                    .build(null));

    private ModBlockEntities() {}
}
