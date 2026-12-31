package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Fabric 方块实体注册：用 Reg 持有者，语义与 Forge 版一致。 */
public final class ModBlockEntities {

    /**
     * 储物室链接方块的方块实体。
     * 1.21.4 移除了 BlockEntityType.Builder，Fabric 侧统一用 FabricBlockEntityTypeBuilder。
     */
    // 这里引用 ModBlocks.STORAGE_LINK.get() 是安全的：
    // Registry.BLOCK 由 Blocks 类初始化时创建，而 Registry.BLOCK_ENTITY_TYPE 由
    // TileEntityType 类初始化时创建，后者静态初始化引用了 Blocks，
    // 因此 BLOCK 注册表必然先于 BLOCK_ENTITY_TYPE 创建，Register 事件也按此顺序触发。

    public static final Reg<BlockEntityType<StorageLinkBlockEntity>> STORAGE_LINK =
            Reg.of(BuiltInRegistries.BLOCK_ENTITY_TYPE, "storage_link",
                    FabricBlockEntityTypeBuilder.create(StorageLinkBlockEntity::new,
                            ModBlocks.STORAGE_LINK.get()).build());

    /** 静态字段在类加载时完成注册，保留方法以对齐源本的 bootstrap 调用形状。 */
    public static void bootstrap() {}

    private ModBlockEntities() {}
}
