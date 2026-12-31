package com.anotherstar.lolipickaxe.item;

import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.world.World;
import net.minecraft.block.Block;

import java.util.List;
import net.minecraft.util.text.TranslationTextComponent;

/** 方块物品，携带可配置悬浮提示。 */
public class LegacyBlockItem extends BlockItem {public static final class Tooltip {
    private final String key;

    public Tooltip(String key) {
        this.key = key;
    }

    public String key() { return key; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Tooltip)) return false;
            Tooltip other = (Tooltip) o;
            return java.util.Objects.equals(this.key, other.key);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hashCode(this.key);
        }

        @Override
        public String toString() {
            return "Tooltip(" + "key=" + this.key + ")";
        }
    }

    private final Tooltip tooltip;

    public LegacyBlockItem(Block block, Properties props, Tooltip tooltip) {
        super(block, props);
        this.tooltip = tooltip;
    }

    @Override
    public void addInformation(ItemStack stack, World level, List<ITextComponent> lines, ITooltipFlag flag) {
        if (tooltip != null) lines.add(new TranslationTextComponent(tooltip.key()).mergeStyle(TextFormatting.GRAY));
    }
}
