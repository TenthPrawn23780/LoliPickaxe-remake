package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity;
import net.minecraft.tileentity.TileEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.fml.RegistryObject;

public class ModBlockEntities {

    public static final DeferredRegister<TileEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.TILE_ENTITIES, LoliPickaxe.MODID);

    public static final RegistryObject<TileEntityType<StorageLinkBlockEntity>> STORAGE_LINK =
            BLOCK_ENTITIES.register("storage_link",
                    () -> TileEntityType.Builder.create(StorageLinkBlockEntity::new, ModBlocks.STORAGE_LINK.get()).build(null));

    private ModBlockEntities() {}
}
