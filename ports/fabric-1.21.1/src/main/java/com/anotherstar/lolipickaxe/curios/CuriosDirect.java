package com.anotherstar.lolipickaxe.curios;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import java.util.List;

/**
 * Curios 空实现（Fabric 版）。
 * 按用户要求 Fabric 不适配饰品栏：所有方法返回空/无操作，
 * CuriosCompat 的平台探测在 Fabric 上永远为 false，因此这些方法不会被调用。
 */
public final class CuriosDirect {

    private CuriosDirect() {}

    public static void registerItems() {}
    public static List<ItemStack> stacks(Player player) { return List.of(); }
    public static int slotCount(Player player, String type) { return 0; }
    public static void ensureSlot(Player player, String type, int desired) {}
    public static int occupied(Player player, String type) { return 0; }
    public static void setSlotCount(Player player, String type, int target) {}
    public static boolean replace(Player player, ItemStack oldStack, ItemStack newStack) { return false; }
    public static void enforceSingleLoli(Player player) {}
    public static ItemStack firstLoli(Player player) { return ItemStack.EMPTY; }
}
