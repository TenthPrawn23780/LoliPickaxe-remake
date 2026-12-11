package com.anotherstar.lolipickaxe.item;

import com.anotherstar.lolipickaxe.config.LoliConfig;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.TooltipFlag;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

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

    @Override
    public void appendHoverText(ItemStack stack, @Nullable World world, List<ITextComponent> tooltip, TooltipFlag flag) {
        // 氪金萝莉不显示普通萝莉的升级行，只显示自身功能提示。
        tooltip.add(new StringTextComponent("已在GitHub上开源"));

        int factorial = com.anotherstar.lolipickaxe.core.Factorial.level(stack);
        if (factorial > 0) {
            int range = 1 + 2 * (int) Math.min(4096, com.anotherstar.lolipickaxe.core.Factorial.digRange(stack));
            tooltip.add(new TranslationTextComponent("loliPickaxe.curRange", range, range, range));
        }

        feature(tooltip, LoliConfig.loliPickaxeMandatoryDrop, "loliPickaxe.mandatoryDrop");
        feature(tooltip, LoliConfig.loliPickaxeAutoAccept, "loliPickaxe.autoAccept");
        if (LoliConfig.killRange > 0) {
            int k = LoliConfig.killRange * 2 + 1;
            tooltip.add(new TranslationTextComponent("loliPickaxe.killRange", k, k, k));
        }
        feature(tooltip, LoliConfig.blueScreenAttack, "loliPickaxe.blueScreenAttack");
        feature(tooltip, LoliConfig.exitAttack, "loliPickaxe.exitAttack");
        feature(tooltip, LoliConfig.failRespondAttack, "loliPickaxe.failRespondAttack");
        feature(tooltip, LoliConfig.kickPlayer, "loliPickaxe.kickPlayer");
        feature(tooltip, LoliConfig.loliPickaxeDropItems, "loliPickaxe.dropItems");
        feature(tooltip, LoliConfig.loliPickaxeInfiniteBattery, "loliPickaxe.infiniteBattery");
    }

    private static void feature(List<ITextComponent> tooltip, boolean on, String key) {
        if (on) tooltip.add(new TranslationTextComponent(key));
    }

    /** 创造页样本：氪金萝莉即全满状态。 */
    public static ItemStack maxedStack(Item item) {
        return SmallLoliPickaxeItem.maxedStack(item);
    }

    /** 供 UI 判定的只读辅助。 */
    private static final List<ITextComponent> NONE = new ArrayList<ITextComponent>();
}
