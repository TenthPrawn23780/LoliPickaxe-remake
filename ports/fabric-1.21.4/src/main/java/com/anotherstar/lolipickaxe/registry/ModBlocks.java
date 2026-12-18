package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.block.LoliAltarBlock;
import com.anotherstar.lolipickaxe.block.PasswordWorkbenchBlock;
import com.anotherstar.lolipickaxe.block.SafeEffectTntBlock;
import com.anotherstar.lolipickaxe.item.LegacyBlockItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public class ModBlocks {

    /**
     * 1.21.4 的 Block 构造器要求 BlockBehaviour.Properties 已通过 setId(ResourceKey) 设置注册 id，
     * 否则抛 "Block id not set"；Fabric 是「先构造后注册」，必须在 new XxxBlock(...) 之前设好。
     */
    private static BlockBehaviour.Properties blockProps(String name, BlockBehaviour.Properties props) {
        return props.setId(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.BLOCK,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                        com.anotherstar.lolipickaxe.LoliPickaxe.MODID, name)));
    }

    public static final Reg<Block> LOLI_ALTAR = register("loli_altar",
            new LoliAltarBlock(blockProps("loli_altar",
                    BlockBehaviour.Properties.ofFullCopy(Blocks.OBSIDIAN).mapColor(MapColor.COLOR_BLUE)
                            .strength(3.0F, 1200.0F).lightLevel(s -> 7).noOcclusion())),
            "tooltip.lolipickaxe.loli_altar");

    public static final Reg<Block> PASSWORD_WORKBENCH = register("password_workbench",
            new PasswordWorkbenchBlock(blockProps("password_workbench",
                    BlockBehaviour.Properties.ofFullCopy(Blocks.CRAFTING_TABLE))),
            "tooltip.lolipickaxe.password_workbench");

    public static final Reg<Block> LOLI_BLUE_SCREEN_TNT = register("loli_blue_screen_tnt",
            new SafeEffectTntBlock(SafeEffectTntBlock.EffectType.BLUE_SCREEN,
                    blockProps("loli_blue_screen_tnt",
                            BlockBehaviour.Properties.ofFullCopy(Blocks.TNT).mapColor(MapColor.COLOR_LIGHT_BLUE))),
            "tooltip.lolipickaxe.blue_screen_tnt");

    public static final Reg<Block> LOLI_EXIT_TNT = register("loli_exit_tnt",
            new SafeEffectTntBlock(SafeEffectTntBlock.EffectType.EXIT,
                    blockProps("loli_exit_tnt",
                            BlockBehaviour.Properties.ofFullCopy(Blocks.TNT).mapColor(MapColor.COLOR_RED))),
            "tooltip.lolipickaxe.exit_tnt");

    public static final Reg<Block> LOLI_FAIL_RESPOND_TNT = register("loli_fail_respond_tnt",
            new SafeEffectTntBlock(SafeEffectTntBlock.EffectType.FAIL_RESPOND,
                    blockProps("loli_fail_respond_tnt",
                            BlockBehaviour.Properties.ofFullCopy(Blocks.TNT).mapColor(MapColor.COLOR_PURPLE))),
            "tooltip.lolipickaxe.fail_respond_tnt");

    /** 储物室链接方块：注册名与主工程一致。 */
    public static final Reg<Block> STORAGE_LINK = register("storage_link_block",
            new com.anotherstar.lolipickaxe.link.StorageLinkBlock(
                    blockProps("storage_link_block",
                            BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK)
                                    .strength(3.0F, 1200.0F).noOcclusion())),
            "tooltip.lolipickaxe.storage_link");

    private static Reg<Block> register(String name, Block block, String tooltipKey) {
        Reg<Block> reg = Reg.of(BuiltInRegistries.BLOCK, name, block);
        // 1.21.4 的 Item 构造器要求 Properties 已经设置注册 id，否则抛 "Item id not set"。
        Item.Properties props = new Item.Properties().setId(
                net.minecraft.resources.ResourceKey.create(
                        net.minecraft.core.registries.Registries.ITEM,
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                                com.anotherstar.lolipickaxe.LoliPickaxe.MODID, name)));
        Reg.of(BuiltInRegistries.ITEM, name,
                new LegacyBlockItem(reg.get(), props, new LegacyBlockItem.Tooltip(tooltipKey)));
        return reg;
    }

    public static void bootstrap() {}

    private ModBlocks() {}
}
