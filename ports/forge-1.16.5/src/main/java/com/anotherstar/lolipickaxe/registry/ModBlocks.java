package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 方块注册表。
 *
 * <p>1.16.5 的储物室链接方块需要 BlockEntity 支持，wait 后续 link 层接入时替换为
 * 真正的 {@code StorageLinkBlock}；这里先注册一个可放置的功能等价方块占位，
 * 保证配方与创造页不会因为缺失物品而崩溃。</p>
 */
public final class ModBlocks {

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, LoliPickaxe.MODID);

    public static final DeferredRegister<net.minecraft.item.Item> BLOCK_ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, LoliPickaxe.MODID);

    public static final RegistryObject<Block> STORAGE_LINK = BLOCKS.register("storage_link_block",
            () -> new Block(Block.Properties.create(Material.IRON).hardnessAndResistance(5.0F, 1200.0F)));

    public static final RegistryObject<net.minecraft.item.Item> STORAGE_LINK_ITEM =
            BLOCK_ITEMS.register("storage_link_block",
                    () -> new net.minecraft.item.BlockItem(STORAGE_LINK.get(),
                            new net.minecraft.item.Item.Properties().maxStackSize(1)));

    private ModBlocks() {}
}
