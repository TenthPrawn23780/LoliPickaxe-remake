package com.anotherstar.lolipickaxe.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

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
        super(new Item.Properties().stacksTo(64));
        this.type = type;
    }

    public UpgradeType type() { return type; }

    /** 档位（1..maxLevel） */
    public static int tier(ItemStack stack) {
        // 1.20.5+ 的 getDamageValue() 会被 getMaxDamage() 钳制，没有耐久的物品恒为 0。
        // 档位存在 DAMAGE 组件里，必须直接读组件才能拿到真实值。
        int raw = stack.getOrDefault(net.minecraft.core.component.DataComponents.DAMAGE, 0);
        return Math.max(0, raw) + 1;
    }

    /** 原版 item.loliMaterial.N：0 = 一级。 */
    static Component tierName(int tier) {
        return Component.translatable("item.loliMaterial." + Math.max(0, tier - 1));
    }

    /** 满档名称：item.loliMaterial.end（终极）。 */
    static Component endName() {
        return Component.translatable("item.loliMaterial.end");
    }

    @Override
    public Component getName(ItemStack stack) {
        Component base = Component.translatable("item.lolipickaxe." + type.itemName);
        if (type.maxLevel <= 1) return base; // 原版 getHasSubtypes()==false
        int tier = Math.max(1, Math.min(tier(stack), type.maxLevel));
        Component level = tier >= type.maxLevel ? endName() : tierName(tier);
        return Component.translatable("item.loliMaterialFormat", base, level);
    }

    @Override public int getEnchantmentValue() { return 0; }
    @Override public boolean isEnchantable(ItemStack stack) { return false; }

    /**
     * 档位存在 damage 里，但物品没有 maxDamage：1.21.1 的 isBarVisible 默认按
     * isDamaged() 判定，会画出一条异常耐久条（用户明确不接受）。直接隐藏。
     */
    @Override public boolean isBarVisible(ItemStack stack) { return false; }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int tier = Math.max(1, Math.min(tier(stack), type.maxLevel));
        if (tier >= type.maxLevel) return; // 原版满档不显示配方提示
        Component current = tierName(tier);
        Component next = tier + 1 >= type.maxLevel ? endName() : tierName(tier + 1);
        Component last = tierName(type.maxLevel);
        tooltip.add(Component.translatable("item.loliMaterial.recipe", current, next, last));
    }
}
