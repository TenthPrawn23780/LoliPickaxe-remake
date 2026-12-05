package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.block.LoliAltarBlock;
import com.anotherstar.lolipickaxe.block.PasswordWorkbenchBlock;
import com.anotherstar.lolipickaxe.block.SafeEffectTntBlock;
import com.anotherstar.lolipickaxe.block.StorageLinkBlock;
import com.anotherstar.lolipickaxe.item.LegacyBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Supplier;

public class ModBlocks {

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, LoliPickaxe.MODID);

    public static final DeferredRegister<Item> BLOCK_ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, LoliPickaxe.MODID);

    public static final RegistryObject<Block> LOLI_ALTAR = register("loli_altar",
            () -> new LoliAltarBlock(BlockBehaviour.Properties.copy(Blocks.OBSIDIAN).mapColor(MapColor.COLOR_BLUE)
                    .strength(3.0F, 1200.0F).lightLevel(s -> 7).noOcclusion()),
            "tooltip.lolipickaxe.loli_altar");

    public static final RegistryObject<Block> PASSWORD_WORKBENCH = register("password_workbench",
            () -> new PasswordWorkbenchBlock(BlockBehaviour.Properties.copy(Blocks.CRAFTING_TABLE)),
            "tooltip.lolipickaxe.password_workbench");

    public static final RegistryObject<Block> LOLI_BLUE_SCREEN_TNT = register("loli_blue_screen_tnt",
            () -> new SafeEffectTntBlock(SafeEffectTntBlock.EffectType.BLUE_SCREEN,
                    BlockBehaviour.Properties.copy(Blocks.TNT).mapColor(MapColor.COLOR_LIGHT_BLUE)),
            "tooltip.lolipickaxe.blue_screen_tnt");

    public static final RegistryObject<Block> LOLI_EXIT_TNT = register("loli_exit_tnt",
            () -> new SafeEffectTntBlock(SafeEffectTntBlock.EffectType.EXIT,
                    BlockBehaviour.Properties.copy(Blocks.TNT).mapColor(MapColor.COLOR_RED)),
            "tooltip.lolipickaxe.exit_tnt");

    public static final RegistryObject<Block> LOLI_FAIL_RESPOND_TNT = register("loli_fail_respond_tnt",
            () -> new SafeEffectTntBlock(SafeEffectTntBlock.EffectType.FAIL_RESPOND,
                    BlockBehaviour.Properties.copy(Blocks.TNT).mapColor(MapColor.COLOR_PURPLE)),
            "tooltip.lolipickaxe.fail_respond_tnt");

    public static final RegistryObject<Block> STORAGE_LINK = register("storage_link_block",
            () -> new StorageLinkBlock(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK)
                    .strength(3.0F, 1200.0F).noOcclusion()),
            "tooltip.lolipickaxe.storage_link");

    private static <T extends Block> RegistryObject<T> register(String name, Supplier<T> block, String tooltipKey) {
        RegistryObject<T> reg = BLOCKS.register(name, block);
        BLOCK_ITEMS.register(name, () -> new LegacyBlockItem(reg.get(),
                new Item.Properties(), new LegacyBlockItem.Tooltip(tooltipKey)));
        return reg;
    }

    private ModBlocks() {}
}
