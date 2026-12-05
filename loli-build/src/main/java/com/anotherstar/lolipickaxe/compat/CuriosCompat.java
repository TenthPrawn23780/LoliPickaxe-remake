package com.anotherstar.lolipickaxe.compat;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Curios API 软兼容：未安装时全部安全跳过，不把 Curios 变成硬依赖。 */
public final class CuriosCompat {

    private static boolean unavailable;
    private static Method getCuriosInventory;
    private static Method resolve;
    private static Method getCurios;
    private static Method getStacks;
    private static Method getSlots;
    private static Method getStackInSlot;
    private static Method setStackInSlot;
    private static Method growSlotType;

    private CuriosCompat() {}

    public static List<ItemStack> stacks(Player player) {
        if (player != null && ModList.get().isLoaded("curios")) return CuriosDirect.stacks(player);
        List<ItemStack> result = new ArrayList<>();
        if (player == null || unavailable) return result;
        try {
            Object handler = handler(player);
            if (handler == null) return result;
            @SuppressWarnings("unchecked")
            Map<String, Object> curios = (Map<String, Object>) getCurios.invoke(handler);
            for (Object stacksHandler : curios.values()) {
                Object stacks = getStacks.invoke(stacksHandler);
                int slots = (Integer) getSlots.invoke(stacks);
                for (int i = 0; i < slots; i++) {
                    Object stack = getStackInSlot.invoke(stacks, i);
                    if (stack instanceof ItemStack item && !item.isEmpty()) result.add(item);
                }
            }
        } catch (Throwable ignored) {
            // 单个玩家的 Curios 数据异常不影响主流程。
        }
        return result;
    }

    /** 修改 Curios 槽位里的物品；返回是否成功写回。 */
    public static boolean replace(Player player, ItemStack oldStack, ItemStack newStack) {
        if (player != null && ModList.get().isLoaded("curios")) return CuriosDirect.replace(player, oldStack, newStack);
        if (player == null || unavailable) return false;
        try {
            Object handler = handler(player);
            if (handler == null) return false;
            @SuppressWarnings("unchecked")
            Map<String, Object> curios = (Map<String, Object>) getCurios.invoke(handler);
            for (Object stacksHandler : curios.values()) {
                Object stacks = getStacks.invoke(stacksHandler);
                int slots = (Integer) getSlots.invoke(stacks);
                for (int i = 0; i < slots; i++) {
                    Object stack = getStackInSlot.invoke(stacks, i);
                    if (stack == oldStack || (stack instanceof ItemStack item
                            && (ItemStack.isSameItemSameTags(item, oldStack) || ItemStack.isSameItem(item, oldStack)))) {
                        setStackInSlot.invoke(stacks, i, newStack);
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static int slotCount(Player player, String type) {
        if (player != null && ModList.get().isLoaded("curios")) return CuriosDirect.slotCount(player, type);
        if (player == null || unavailable) return 0;
        try {
            Object handler = handler(player);
            if (handler == null) return 0;
            @SuppressWarnings("unchecked")
            Map<String, Object> curios = (Map<String, Object>) getCurios.invoke(handler);
            Object stacksHandler = curios.get(type);
            if (stacksHandler == null) return 0;
            Object stacks = getStacks.invoke(stacksHandler);
            return (Integer) getSlots.invoke(stacks);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    /** 只增不减，避免取下萝莉时把已经放进饰品栏的物品挤掉。 */
    public static void ensureSlot(Player player, String type, int desired) {
        if (player != null && ModList.get().isLoaded("curios")) {
            CuriosDirect.ensureSlot(player, type, desired);
            return;
        }
        if (player == null || unavailable || desired <= 0) return;
        try {
            Object handler = handler(player);
            if (handler == null) return;
            int current = slotCount(player, type);
            if (current >= desired) return;
            growSlotType.invoke(handler, type, desired - current);
        } catch (Throwable ignored) {
        }
    }

    public static int occupied(Player player, String type) {
        if (player != null && ModList.get().isLoaded("curios")) return CuriosDirect.occupied(player, type);
        if (player == null || unavailable) return 0;
        try {
            Object handler = handler(player);
            if (handler == null) return 0;
            @SuppressWarnings("unchecked")
            Map<String, Object> curios = (Map<String, Object>) getCurios.invoke(handler);
            Object stacksHandler = curios.get(type);
            if (stacksHandler == null) return 0;
            Object stacks = getStacks.invoke(stacksHandler);
            int slots = (Integer) getSlots.invoke(stacks);
            int occupied = 0;
            for (int i = 0; i < slots; i++) {
                Object stack = getStackInSlot.invoke(stacks, i);
                if (stack instanceof ItemStack item && !item.isEmpty()) occupied++;
            }
            return occupied;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    public static void setSlotCount(Player player, String type, int target) {
        if (player != null && ModList.get().isLoaded("curios")) {
            CuriosDirect.setSlotCount(player, type, target);
            return;
        }
        if (player == null || unavailable) return;
        try {
            Object handler = handler(player);
            if (handler == null) return;
            int current = slotCount(player, type);
            if (target == current) return;
            if (target > current) growSlotType.invoke(handler, type, target - current);
            else {
                Method shrink = handler.getClass().getMethod("shrinkSlotType", String.class, int.class);
                shrink.invoke(handler, type, current - target);
            }
        } catch (Throwable ignored) {
        }
    }

    public static ItemStack firstLoli(Player player) {
        if (player != null && ModList.get().isLoaded("curios")) return CuriosDirect.firstLoli(player);
        for (ItemStack stack : stacks(player)) {
            if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) return stack;
        }
        return ItemStack.EMPTY;
    }

    public static boolean isLoliInCurios(Player player) {
        return !firstLoli(player).isEmpty();
    }

    /** 如果出现多个萝莉（旧存档/异常），保留第一个，其余退回背包。 */
    public static void enforceSingleLoli(Player player) {
        if (player == null || unavailable) return;
        List<ItemStack> lolis = new ArrayList<>();
        for (ItemStack stack : stacks(player)) {
            if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) lolis.add(stack);
        }
        for (int i = 1; i < lolis.size(); i++) {
            ItemStack extra = lolis.get(i).copy();
            if (replace(player, lolis.get(i), ItemStack.EMPTY)) {
                if (!player.getInventory().add(extra)) {
                    player.drop(extra, false);
                }
            }
        }
    }

    private static Object handler(Player player) throws Exception {
        init();
        Object lazy = getCuriosInventory.invoke(null, player);
        if (lazy == null) return null;
        Object resolved = resolve.invoke(lazy);
        if (resolved instanceof Optional<?> optional) return optional.orElse(null);
        return resolved;
    }

    private static void init() throws Exception {
        if (getCuriosInventory != null) return;
        if (unavailable) throw new IllegalStateException("curios unavailable");
        try {
            Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            getCuriosInventory = api.getMethod("getCuriosInventory", net.minecraft.world.entity.LivingEntity.class);
            Class<?> lazyClass = Class.forName("net.minecraftforge.common.util.LazyOptional");
            resolve = lazyClass.getMethod("resolve");
            Class<?> handlerClass = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
            getCurios = handlerClass.getMethod("getCurios");
            growSlotType = handlerClass.getMethod("growSlotType", String.class, int.class);
            Class<?> stacksHandlerClass = Class.forName("top.theillusivec4.curios.api.type.capability.ICurioStacksHandler");
            getStacks = stacksHandlerClass.getMethod("getStacks");
            Class<?> dynamic = Class.forName("top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler");
            getSlots = dynamic.getMethod("getSlots");
            getStackInSlot = dynamic.getMethod("getStackInSlot", int.class);
            setStackInSlot = dynamic.getMethod("setStackInSlot", int.class, ItemStack.class);
        } catch (Throwable error) {
            unavailable = true;
            throw new IllegalStateException(error);
        }
    }
}
