package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModBlockEntities {

    // 1.21.1：ForgeRegistries.BLOCK_ENTITY_TYPES -> Registries.BLOCK_ENTITY_TYPE（注意单数）
    // 这里引用 ModBlocks.STORAGE_LINK.get() 是安全的：
    // Registry.BLOCK 由 Blocks 类初始化时创建，而 Registry.BLOCK_ENTITY_TYPE 由
    // TileEntityType 类初始化时创建，后者静态初始化引用了 Blocks，
    // 因此 BLOCK 注册表必然先于 BLOCK_ENTITY_TYPE 创建，Register 事件也按此顺序触发。

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Constants.MODID);

    public static final RegistryObject<BlockEntityType<com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity>> STORAGE_LINK =
            BLOCK_ENTITIES.register("storage_link", () -> BlockEntityType.Builder
                    .of(com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity::new, ModBlocks.STORAGE_LINK.get())
                    // 1.21.1：仍需要传 DataFixer 类型参数（传 null，与主工程一致）。
                    .build(null));

    private ModBlockEntities() {}
}
