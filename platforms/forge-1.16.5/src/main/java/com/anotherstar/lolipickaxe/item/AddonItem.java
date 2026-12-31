package com.anotherstar.lolipickaxe.item;

import net.minecraft.util.text.ITextComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.world.World;

import java.util.List;
import net.minecraft.util.text.TranslationTextComponent;

/**
 * 升级材料共用类；档位存 damage，档位 = damage + 1。
 * 名称与提示完全沿用 1.12.2 原版 ItemLoliPickaxeMaterial 的规则：
 * - 名称 = 档位名 + 基础名（如「一级回到过去升级」），满档显示「终极」。
 * - 只有单档材料（自动熔炼 / 飞行）不带档位前缀。
 * - 提示：九个X升级合成一个Y升级,共Z级。
 */
public class AddonItem extends Item {

    private final UpgradeType type;

    public AddonItem(UpgradeType type) {
        super(new Item.Properties().maxStackSize(64));
        this.type = type;
    }

    public UpgradeType type() { return type; }

    /** 档位（1..maxLevel） */
    public static int tier(ItemStack stack) {
        return Math.max(0, stack.getDamage()) + 1;
    }

    /** 原版 item.loliMaterial.N：0 = 一级。 */
    static ITextComponent tierName(int tier) {
        return new TranslationTextComponent("item.loliMaterial." + Math.max(0, tier - 1));
    }

    /** 满档名称：item.loliMaterial.end（终极）。 */
    static ITextComponent endName() {
        return new TranslationTextComponent("item.loliMaterial.end");
    }

    @Override
    public ITextComponent getDisplayName(ItemStack stack) {
        ITextComponent base = new TranslationTextComponent("item.lolipickaxe." + type.itemName);
        if (type.maxLevel <= 1) return base; // 原版 getHasSubtypes()==false
        int tier = Math.max(1, Math.min(tier(stack), type.maxLevel));
        ITextComponent level = tier >= type.maxLevel ? endName() : tierName(tier);
        return new TranslationTextComponent("item.loliMaterialFormat", base, level);
    }

    @Override public int getItemEnchantability() { return 0; }
    @Override public boolean isEnchantable(ItemStack stack) { return false; }

    @Override
    public void addInformation(ItemStack stack, World level, List<ITextComponent> tooltip, ITooltipFlag flag) {
        int tier = Math.max(1, Math.min(tier(stack), type.maxLevel));
        if (tier >= type.maxLevel) return; // 原版满档不显示配方提示
        ITextComponent current = tierName(tier);
        ITextComponent next = tier + 1 >= type.maxLevel ? endName() : tierName(tier + 1);
        ITextComponent last = tierName(type.maxLevel);
        tooltip.add(new TranslationTextComponent("item.loliMaterial.recipe", current, next, last));
    }

    /**
     * 档位存在 damage 里，但物品没有 maxDamage：默认按 isDamaged() 判定，
     * 会画出一条异常耐久条（用户明确不接受）。直接隐藏。
     */
    @Override public boolean showDurabilityBar(ItemStack stack) { return false; }
}
