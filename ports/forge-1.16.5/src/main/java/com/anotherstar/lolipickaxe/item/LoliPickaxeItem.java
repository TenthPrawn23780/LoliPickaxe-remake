package com.anotherstar.lolipickaxe.item;

import com.anotherstar.lolipickaxe.config.LoliConfig;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;

import javax.annotation.Nullable;

/**
 * 氪金萝莉：普通萝莉的完全升级版（神器）。
 *
 * <p>1.16.5 的文本组件没有流式样式色板（Style 体系与 1.20 不同），
 * 名称改用普通翻译名；工具提示仍逐项显示功能开关，行为与 1.20.1 一致。</p>
 */
public class LoliPickaxeItem extends SmallLoliPickaxeItem {

    public LoliPickaxeItem(Item.Properties props) {
        super(props);
    }

    @Override
    public ITextComponent getName(ItemStack stack) {
        return new TranslationTextComponent("item.lolipickaxe.loli_pickaxe");
    }

    /** 1.16.5 没有 hover 名缓存刷新需求，保持父类 tick 即可。 */
    @Override
    public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, world, entity, slot, selected);
    }

    /** 创造页样本：氪金萝莉即全满状态。 */
    public static ItemStack maxedStack(Item item) {
        return SmallLoliPickaxeItem.maxedStack(item);
    }
}
