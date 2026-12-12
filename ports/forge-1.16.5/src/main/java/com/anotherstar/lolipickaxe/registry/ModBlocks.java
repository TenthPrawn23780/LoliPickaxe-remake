package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.item.LegacyBlockItem;
import com.anotherstar.lolipickaxe.block.LoliAltarBlock;
import com.anotherstar.lolipickaxe.block.PasswordWorkbenchBlock;
import com.anotherstar.lolipickaxe.block.SafeEffectTntBlock;
import com.anotherstar.lolipickaxe.link.StorageLinkBlock;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.material.MaterialColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.function.Supplier;

/**
 * 方块与方块物品注册（1.16.5）。
 *
 * <p>1.16.5 的方块属性是 {@link AbstractBlock.Properties}：{@code create(Material)} 新建、
 * {@code from(block)} 复制，硬度/抗性用 {@code hardnessAndResistance}，
 * 发光用 {@code setLightLevel}，非完整方块用 {@code notSolid()}。</p>
 */
public class ModBlocks {

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, LoliPickaxe.MODID);

    public static final DeferredRegister<Item> BLOCK_ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, LoliPickaxe.MODID);

    public static final RegistryObject<Block> LOLI_ALTAR = register("loli_altar",
            () -> new LoliAltarBlock(AbstractBlock.Properties.create(Material.ROCK, MaterialColor.BLUE)
                    .hardnessAndResistance(3.0F, 1200.0F).setLightLevel(state -> 7).notSolid()),
            "tooltip.lolipickaxe.loli_altar");

    public static final RegistryObject<Block> PASSWORD_WORKBENCH = register("password_workbench",
            () -> new PasswordWorkbenchBlock(AbstractBlock.Properties.from(Blocks.CRAFTING_TABLE)),
            "tooltip.lolipickaxe.password_workbench");

    public static final RegistryObject<Block> LOLI_BLUE_SCREEN_TNT = register("loli_blue_screen_tnt",
            () -> new SafeEffectTntBlock(SafeEffectTntBlock.EffectType.BLUE_SCREEN,
                    AbstractBlock.Properties.from(Blocks.TNT).sound(SoundType.GROUND)),
            "tooltip.lolipickaxe.blue_screen_tnt");

    public static final RegistryObject<Block> LOLI_EXIT_TNT = register("loli_exit_tnt",
            () -> new SafeEffectTntBlock(SafeEffectTntBlock.EffectType.EXIT,
                    AbstractBlock.Properties.from(Blocks.TNT).sound(SoundType.GROUND)),
            "tooltip.lolipickaxe.exit_tnt");

    public static final RegistryObject<Block> LOLI_FAIL_RESPOND_TNT = register("loli_fail_respond_tnt",
            () -> new SafeEffectTntBlock(SafeEffectTntBlock.EffectType.FAIL_RESPOND,
                    AbstractBlock.Properties.from(Blocks.TNT).sound(SoundType.GROUND)),
            "tooltip.lolipickaxe.fail_respond_tnt");

    public static final RegistryObject<Block> STORAGE_LINK = register("storage_link_block",
            () -> new StorageLinkBlock(AbstractBlock.Properties.create(Material.IRON, MaterialColor.IRON)
                    .hardnessAndResistance(3.0F, 1200.0F).notSolid()),
            "tooltip.lolipickaxe.storage_link");

    private static <T extends Block> RegistryObject<T> register(String name, Supplier<T> block, String tooltipKey) {
        RegistryObject<T> reg = BLOCKS.register(name, block);
        BLOCK_ITEMS.register(name, () -> new LegacyBlockItem(reg.get(),
                new Item.Properties().group(ItemGroup.BUILDING_BLOCKS),
                new LegacyBlockItem.Tooltip(tooltipKey)));
        return reg;
    }

    private ModBlocks() {}
}
