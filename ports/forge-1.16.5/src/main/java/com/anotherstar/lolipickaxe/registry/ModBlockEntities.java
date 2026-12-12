package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity;
import net.minecraft.tileentity.TileEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.fml.RegistryObject;

public class ModBlockEntities {
    // 这里引用 ModBlocks.STORAGE_LINK.get() 是安全的：
    // Registry.BLOCK 由 Blocks 类初始化时创建，而 Registry.BLOCK_ENTITY_TYPE 由
    // TileEntityType 类初始化时创建，后者静态初始化引用了 Blocks，
    // 因此 BLOCK 注册表必然先于 BLOCK_ENTITY_TYPE 创建，Register 事件也按此顺序触发。


    public static final DeferredRegister<TileEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.TILE_ENTITIES, LoliPickaxe.MODID);

    public static final RegistryObject<TileEntityType<StorageLinkBlockEntity>> STORAGE_LINK =
            BLOCK_ENTITIES.register("storage_link",
                    () -> TileEntityType.Builder.create(StorageLinkBlockEntity::new, ModBlocks.STORAGE_LINK.get()).build(null));

    private ModBlockEntities() {}
}
