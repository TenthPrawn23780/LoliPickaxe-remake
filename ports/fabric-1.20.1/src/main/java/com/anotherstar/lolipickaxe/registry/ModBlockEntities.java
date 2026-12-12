package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Fabric 方块实体注册：用 Reg 持有者，语义与 Forge 版一致。 */
public final class ModBlockEntities {

    public static final Reg<BlockEntityType<StorageLinkBlockEntity>> STORAGE_LINK =
            Reg.of(BuiltInRegistries.BLOCK_ENTITY_TYPE, "storage_link",
                    BlockEntityType.Builder.of(StorageLinkBlockEntity::new, ModBlocks.STORAGE_LINK.get())
                            .build(null));

    /** 触发类初始化；实际注册在静态字段初始化时完成。 */
    public static void bootstrap() {}

    private ModBlockEntities() {}
}
