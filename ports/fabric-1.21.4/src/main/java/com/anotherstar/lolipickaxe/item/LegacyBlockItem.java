package com.anotherstar.lolipickaxe.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** 方块物品，携带可配置悬浮提示。 */
public class LegacyBlockItem extends BlockItem {

    public record Tooltip(String key) {}

    private final Tooltip tooltip;

    public LegacyBlockItem(Block block, Properties props, Tooltip tooltip) {
        super(block, props);
        this.tooltip = tooltip;
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (tooltip != null) lines.add(Component.translatable(tooltip.key()).withStyle(ChatFormatting.GRAY));
    }
}
