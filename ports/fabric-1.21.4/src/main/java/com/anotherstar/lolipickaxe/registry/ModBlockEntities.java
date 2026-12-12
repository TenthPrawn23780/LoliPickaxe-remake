package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Fabric 方块实体注册：用 Reg 持有者，语义与 Forge 版一致。 */
public final class ModBlockEntities {

    /**
     * 储物室链接方块的方块实体。
     * 1.21.4 的 BlockEntityType 构造函数参数类型是私有的，无法直接 new；
     * 改用 Registry.register 配合 Builder 替代方案 —— 1.21.4 仍提供
     * BlockEntityType.Builder.of(...).build()（1.21.2+ 移除了 DataFixer 参数）。
     */
    public static final Reg<BlockEntityType<StorageLinkBlockEntity>> STORAGE_LINK =
            Reg.of(BuiltInRegistries.BLOCK_ENTITY_TYPE, "storage_link",
                    BlockEntityType.Builder.<StorageLinkBlockEntity>of(
                            StorageLinkBlockEntity::new, ModBlocks.STORAGE_LINK.get()).build());

    /** 静态字段在类加载时完成注册，保留方法以对齐源本的 bootstrap 调用形状。 */
    public static void bootstrap() {}

    private ModBlockEntities() {}
}
