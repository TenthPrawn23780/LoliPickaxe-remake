package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.link.StorageLinkBlock;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 方块注册表。
 *
 * <p>储物室链接方块持有方块实体（见 {@link ModBlockEntities}），
 * 放置后可用萝莉右键绑定，空手右键打开六面配置界面。</p>
 */
public final class ModBlocks {

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, LoliPickaxe.MODID);

    public static final DeferredRegister<Item> BLOCK_ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, LoliPickaxe.MODID);

    public static final RegistryObject<Block> STORAGE_LINK = BLOCKS.register("storage_link_block",
            () -> new StorageLinkBlock(net.minecraft.block.AbstractBlock.Properties.of(Material.METAL)
                    .hardnessAndResistance(5.0F, 1200.0F)));

    public static final RegistryObject<Item> STORAGE_LINK_ITEM = BLOCK_ITEMS.register("storage_link_block",
            () -> new BlockItem(STORAGE_LINK.get(), new Item.Properties()));

    private ModBlocks() {}
}
