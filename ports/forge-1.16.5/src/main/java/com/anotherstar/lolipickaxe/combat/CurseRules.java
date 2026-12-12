package com.anotherstar.lolipickaxe.combat;

import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

/** 阶乘集合带来的诅咒免疫规则：只“无视”，不改写物品上的附魔。 */
public final class CurseRules {

    private CurseRules() {}

    /** 玩家身上可用的最高阶乘档位。 */
    public static int level(PlayerEntity player) {
        if (player == null || player.inventory == null) return 0;
        int best = 0;
        for (ItemStack stack : HeldLoliEvents.findUsablePickaxes(player)) {
            if (stack.getItem() instanceof SmallLoliPickaxeItem) {
                best = Math.max(best, Factorial.level(stack));
            }
        }
        return best;
    }

    /** 一级起：无视绑定诅咒。 */
    public static boolean ignoresBindingCurse(PlayerEntity player) {
        return level(player) >= 1;
    }

    /** 四级起：无视绑定诅咒与其它诅咒。 */
    public static boolean ignoresAllCurses(PlayerEntity player) {
        return level(player) >= 4;
    }

    /** 物品本身是阶乘萝莉时，也按自身档位无视诅咒。 */
    public static boolean ignoresBindingCurse(ItemStack stack) {
        return stackLevel(stack) >= 1;
    }

    public static boolean ignoresAllCurses(ItemStack stack) {
        return stackLevel(stack) >= 4;
    }

    private static int stackLevel(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof SmallLoliPickaxeItem)) return 0;
        return Factorial.level(stack);
    }
}
