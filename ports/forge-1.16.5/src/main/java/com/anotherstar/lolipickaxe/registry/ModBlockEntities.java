package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity;
import net.minecraft.tileentity.TileEntityType;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** 方块实体注册表（1.16.5 的注册名是 TILE_ENTITIES）。 */
public final class ModBlockEntities {

    public static final DeferredRegister<TileEntityType<?>> TILE_ENTITIES =
            DeferredRegister.create(ForgeRegistries.TILE_ENTITIES, LoliPickaxe.MODID);

    public static final RegistryObject<TileEntityType<StorageLinkBlockEntity>> STORAGE_LINK =
            TILE_ENTITIES.register("storage_link_block",
                    () -> TileEntityType.Builder.<StorageLinkBlockEntity>of(StorageLinkBlockEntity::new,
                            ModBlocks.STORAGE_LINK.get()).build(null));

    private ModBlockEntities() {}
}
