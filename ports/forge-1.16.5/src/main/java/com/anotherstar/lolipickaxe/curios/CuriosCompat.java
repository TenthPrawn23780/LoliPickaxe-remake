package com.anotherstar.lolipickaxe.curios;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

import java.util.List;

/**
 * Curios 软兼容入口：不安装 Curios 时全部返回空/无操作，模组仍可单独运行。
 * 安装时直接调用 CuriosDirect，不使用反射。
 */
public final class CuriosCompat {

    private CuriosCompat() {}

    /** ModList 查询结果固定不变，缓存一次即可；避免每次读饰品都查模组列表。 */
    private static Boolean loadedCache;

    private static boolean loaded() {
        Boolean cached = loadedCache;
        if (cached == null) {
            cached = com.anotherstar.lolipickaxe.api.PlatformHolder.get().isModLoaded("curios");
            loadedCache = cached;
        }
        return cached;
    }

    public static List<ItemStack> stacks(PlayerEntity player) {
        return player != null && loaded() ? CuriosDirect.stacks(player) : java.util.Collections.<ItemStack>emptyList();
    }

    public static boolean replace(PlayerEntity player, ItemStack oldStack, ItemStack newStack) {
        return player != null && loaded() && CuriosDirect.replace(player, oldStack, newStack);
    }

    public static int slotCount(PlayerEntity player, String type) {
        return player != null && loaded() ? CuriosDirect.slotCount(player, type) : 0;
    }

    public static int occupied(PlayerEntity player, String type) {
        return player != null && loaded() ? CuriosDirect.occupied(player, type) : 0;
    }

    public static void ensureSlot(PlayerEntity player, String type, int desired) {
        if (player != null && loaded()) CuriosDirect.ensureSlot(player, type, desired);
    }

    public static void setSlotCount(PlayerEntity player, String type, int target) {
        if (player != null && loaded()) CuriosDirect.setSlotCount(player, type, target);
    }

    public static ItemStack firstLoli(PlayerEntity player) {
        return player != null && loaded() ? CuriosDirect.firstLoli(player) : ItemStack.EMPTY;
    }

    public static boolean isLoliInCurios(PlayerEntity player) {
        return !firstLoli(player).isEmpty();
    }

    public static void enforceSingleLoli(PlayerEntity player) {
        if (player != null && loaded()) CuriosDirect.enforceSingleLoli(player);
    }
}
