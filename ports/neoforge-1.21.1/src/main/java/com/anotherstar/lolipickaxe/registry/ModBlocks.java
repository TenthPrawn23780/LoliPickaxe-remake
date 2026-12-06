package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.function.Supplier;

public class ModBlocks {

    // 1.21.1：Registries.BLOCKS / ITEMS -> Registries.BLOCKS / ITEMS
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(Registries.BLOCK, Constants.MODID);

    public static final DeferredRegister<Item> BLOCK_ITEMS =
            DeferredRegister.create(Registries.ITEM, Constants.MODID);

    // 资源路径与主工程 1.20.1 完全一致。
    public static final DeferredBlock<Block> LOLI_ALTAR = register("loli_altar",
            () -> new com.anotherstar.lolipickaxe.block.LoliAltarBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.OBSIDIAN).mapColor(MapColor.COLOR_BLUE)
                            .strength(3.0F, 1200.0F).lightLevel(s -> 7).noOcclusion()),
            "tooltip.lolipickaxe.loli_altar");

    public static final DeferredBlock<Block> PASSWORD_WORKBENCH = register("password_workbench",
            () -> new com.anotherstar.lolipickaxe.block.PasswordWorkbenchBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.CRAFTING_TABLE)),
            "tooltip.lolipickaxe.password_workbench");

    public static final DeferredBlock<Block> LOLI_BLUE_SCREEN_TNT = register("loli_blue_screen_tnt",
            () -> new com.anotherstar.lolipickaxe.block.SafeEffectTntBlock(
                    com.anotherstar.lolipickaxe.block.SafeEffectTntBlock.EffectType.BLUE_SCREEN,
                    BlockBehaviour.Properties.ofFullCopy(Blocks.TNT).mapColor(MapColor.COLOR_LIGHT_BLUE)),
            "tooltip.lolipickaxe.blue_screen_tnt");

    public static final DeferredBlock<Block> LOLI_EXIT_TNT = register("loli_exit_tnt",
            () -> new com.anotherstar.lolipickaxe.block.SafeEffectTntBlock(
                    com.anotherstar.lolipickaxe.block.SafeEffectTntBlock.EffectType.EXIT,
                    BlockBehaviour.Properties.ofFullCopy(Blocks.TNT).mapColor(MapColor.COLOR_RED)),
            "tooltip.lolipickaxe.exit_tnt");

    public static final DeferredBlock<Block> LOLI_FAIL_RESPOND_TNT = register("loli_fail_respond_tnt",
            () -> new com.anotherstar.lolipickaxe.block.SafeEffectTntBlock(
                    com.anotherstar.lolipickaxe.block.SafeEffectTntBlock.EffectType.FAIL_RESPOND,
                    BlockBehaviour.Properties.ofFullCopy(Blocks.TNT).mapColor(MapColor.COLOR_PURPLE)),
            "tooltip.lolipickaxe.fail_respond_tnt");

    public static final DeferredBlock<Block> STORAGE_LINK = register("storage_link_block",
            () -> new com.anotherstar.lolipickaxe.link.StorageLinkBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK)
                            .strength(3.0F, 1200.0F).noOcclusion()),
            "tooltip.lolipickaxe.storage_link");

    private static <T extends Block> DeferredBlock<T> register(String name, Supplier<T> block, String tooltipKey) {
        DeferredBlock<T> reg = BLOCKS.register(name, block);
        BLOCK_ITEMS.register(name, () -> new com.anotherstar.lolipickaxe.item.LegacyBlockItem(reg.get(),
                new Item.Properties(), new com.anotherstar.lolipickaxe.item.LegacyBlockItem.Tooltip(tooltipKey)));
        return reg;
    }

    private ModBlocks() {}
}
