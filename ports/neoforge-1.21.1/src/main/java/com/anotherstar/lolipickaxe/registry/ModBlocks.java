package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Function;

public class ModBlocks {

    // NeoForge 1.21.1：方块用 DeferredRegister.createBlocks，方块物品用 createItems。
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Constants.MODID);

    public static final DeferredRegister.Items BLOCK_ITEMS = DeferredRegister.createItems(Constants.MODID);

    // 资源路径与主工程 1.20.1 完全一致。
    public static final DeferredBlock<Block> LOLI_ALTAR = register("loli_altar",
            BlockBehaviour.Properties.ofFullCopy(Blocks.OBSIDIAN).mapColor(MapColor.COLOR_BLUE)
                    .strength(3.0F, 1200.0F).lightLevel(s -> 7).noOcclusion(),
            com.anotherstar.lolipickaxe.block.LoliAltarBlock::new,
            "tooltip.lolipickaxe.loli_altar");

    public static final DeferredBlock<Block> PASSWORD_WORKBENCH = register("password_workbench",
            BlockBehaviour.Properties.ofFullCopy(Blocks.CRAFTING_TABLE),
            com.anotherstar.lolipickaxe.block.PasswordWorkbenchBlock::new,
            "tooltip.lolipickaxe.password_workbench");

    public static final DeferredBlock<Block> LOLI_BLUE_SCREEN_TNT = register("loli_blue_screen_tnt",
            BlockBehaviour.Properties.ofFullCopy(Blocks.TNT).mapColor(MapColor.COLOR_LIGHT_BLUE),
            props -> new com.anotherstar.lolipickaxe.block.SafeEffectTntBlock(
                    com.anotherstar.lolipickaxe.block.SafeEffectTntBlock.EffectType.BLUE_SCREEN, props),
            "tooltip.lolipickaxe.blue_screen_tnt");

    public static final DeferredBlock<Block> LOLI_EXIT_TNT = register("loli_exit_tnt",
            BlockBehaviour.Properties.ofFullCopy(Blocks.TNT).mapColor(MapColor.COLOR_RED),
            props -> new com.anotherstar.lolipickaxe.block.SafeEffectTntBlock(
                    com.anotherstar.lolipickaxe.block.SafeEffectTntBlock.EffectType.EXIT, props),
            "tooltip.lolipickaxe.exit_tnt");

    public static final DeferredBlock<Block> LOLI_FAIL_RESPOND_TNT = register("loli_fail_respond_tnt",
            BlockBehaviour.Properties.ofFullCopy(Blocks.TNT).mapColor(MapColor.COLOR_PURPLE),
            props -> new com.anotherstar.lolipickaxe.block.SafeEffectTntBlock(
                    com.anotherstar.lolipickaxe.block.SafeEffectTntBlock.EffectType.FAIL_RESPOND, props),
            "tooltip.lolipickaxe.fail_respond_tnt");

    public static final DeferredBlock<Block> STORAGE_LINK = register("storage_link_block",
            BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).strength(3.0F, 1200.0F).noOcclusion(),
            com.anotherstar.lolipickaxe.link.StorageLinkBlock::new,
            "tooltip.lolipickaxe.storage_link");

    /**
     * 注册方块并同步注册它的方块物品。
     * 方块物品延迟创建，注册填充阶段才会调用 {@code reg.get()}，此时方块已注册完成。
     */
    private static DeferredBlock<Block> register(String name, BlockBehaviour.Properties properties,
            Function<BlockBehaviour.Properties, ? extends Block> factory, String tooltipKey) {
        DeferredBlock<Block> block = BLOCKS.registerBlock(name, factory, properties);
        BLOCK_ITEMS.registerItem(name,
                props -> new com.anotherstar.lolipickaxe.item.LegacyBlockItem(block.get(), props,
                        new com.anotherstar.lolipickaxe.item.LegacyBlockItem.Tooltip(tooltipKey)),
                new Item.Properties());
        return block;
    }

    private ModBlocks() {}
}
