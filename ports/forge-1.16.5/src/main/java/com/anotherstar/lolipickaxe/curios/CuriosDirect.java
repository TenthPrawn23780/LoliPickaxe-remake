package com.anotherstar.lolipickaxe.curios;

import com.anotherstar.lolipickaxe.registry.ModItems;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Curios 软兼容（1.16.5）。
 *
 * <p>Curios 是**可选**模组：本工程不依赖它的 jar，因此这里全部走反射，
 * 未安装时不会因为缺类而崩溃。1.16.5 的 Curios API 与 1.20 完全不同：
 * {@code CuriosApi.getCuriosHelper().getCuriosHandler(player)} 返回
 * {@code LazyOptional<ICuriosItemHandler>}，没有 1.20 的
 * {@code getCuriosInventory(...).resolve()}；槽位操作在
 * {@code ICuriosItemHandler} 上（{@code getStacksHandler / growSlotType / shrinkSlotType /
 * unlockSlotType / processSlots}）。</p>
 */
public final class CuriosDirect {

    private static final String API = "top.theillusivec4.curios.api.CuriosApi";
    private static final String HELPER = "top.theillusivec4.curios.api.CuriosApiHelper";

    private CuriosDirect() {}

    /** 反射缓存：找不到就返回 null，调用方按「未安装」处理。 */
    private static Method method(Class<?> owner, String name, Class<?>... args) {
        if (owner == null) return null;
        try {
            Method m = owner.getMethod(name, args);
            m.setAccessible(true);
            return m;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Class<?> apiClass() {
        try {
            return Class.forName(API);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** CuriosApi.getCuriosHelper()（1.16.5 的入口）。 */
    private static Object helper() {
        Class<?> api = apiClass();
        if (api == null) return null;
        Method m = method(api, "getCuriosHelper");
        try {
            return m == null ? null : m.invoke(null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** ICuriosItemHandler（玩家身上的饰品容器），拿不到返回 null。 */
    private static Object handler(PlayerEntity player) {
        if (player == null) return null;
        Object helper = helper();
        if (helper == null) return null;
        Method m = method(helper.getClass(), "getCuriosHandler", net.minecraft.entity.LivingEntity.class);
        if (m == null) return null;
        try {
            Object lazy = m.invoke(helper, player);
            if (lazy == null) return null;
            Method resolve = method(lazy.getClass(), "resolve");
            Object resolved = resolve == null ? lazy : resolve.invoke(lazy);
            if (resolved instanceof java.util.Optional) {
                return ((java.util.Optional<?>) resolved).orElse(null);
            }
            return resolved;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 所有饰品槽里的物品栈。 */
    public static List<ItemStack> stacks(PlayerEntity player) {
        List<ItemStack> result = new ArrayList<>();
        Object handler = handler(player);
        if (handler == null) return result;
        Method getCurios = method(handler.getClass(), "getCurios");
        if (getCurios == null) return result;
        try {
            Object map = getCurios.invoke(handler);
            if (!(map instanceof Map)) return result;
            for (Object stacksHandler : ((Map<?, ?>) map).values()) {
                Object stacks = invokeNoArg(stacksHandler, "getStacks");
                if (stacks == null) continue;
                int slots = toInt(invokeNoArg(stacks, "getSlots"));
                for (int i = 0; i < slots; i++) {
                    Object stack = invokeInt(stacks, "getStackInSlot", i);
                    if (stack instanceof ItemStack && !((ItemStack) stack).isEmpty()) {
                        result.add((ItemStack) stack);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return result;
    }

    public static void registerItems() {
        Class<?> api = apiClass();
        if (api == null) return;
        Class<?> curioInterface;
        try {
            curioInterface = Class.forName("top.theillusivec4.curios.api.type.capability.ICurioItem");
        } catch (Throwable ignored) {
            // 拿不到 ICurioItem 类型时注册不上，也不影响其它功能。
            return;
        }
        Method register = method(api, "registerCurio", net.minecraft.item.Item.class, curioInterface);
        if (register == null) return;
        try {
            Object curio = java.lang.reflect.Proxy.newProxyInstance(
                    CuriosDirect.class.getClassLoader(),
                    new Class<?>[]{curioInterface},
                    (proxy, m, args) -> {
                        if ("canEquip".equals(m.getName())) {
                            Object identifier = args != null && args.length > 0 ? args[0] : null;
                            return "head".equals(identifier) || "curio".equals(identifier)
                                    || "charm".equals(identifier) || "necklace".equals(identifier);
                        }
                        if ("equals".equals(m.getName())) return proxy == args[0];
                        if ("hashCode".equals(m.getName())) return System.identityHashCode(proxy);
                        if ("toString".equals(m.getName())) return "LoliCurio";
                        return null;
                    });
            register.invoke(null, ModItems.SMALL_LOLI_PICKAXE.get(), curio);
            register.invoke(null, ModItems.LOLI_PICKAXE.get(), curio);
        } catch (Throwable ignored) {
        }
    }

    public static int slotCount(PlayerEntity player, String type) {
        Object handler = handler(player);
        if (handler == null) return 0;
        return slotsForType(handler, type);
    }

    public static int occupied(PlayerEntity player, String type) {
        Object handler = handler(player);
        if (handler == null) return 0;
        Object stacks = stacksForType(handler, type);
        if (stacks == null) return 0;
        int slots = toInt(invokeNoArg(stacks, "getSlots"));
        int occupied = 0;
        for (int i = 0; i < slots; i++) {
            Object stack = invokeInt(stacks, "getStackInSlot", i);
            if (stack instanceof ItemStack && !((ItemStack) stack).isEmpty()) occupied++;
        }
        return occupied;
    }

    public static void ensureSlot(PlayerEntity player, String type, int desired) {
        int current = slotCount(player, type);
        if (desired > current) setSlotCount(player, type, desired);
    }

    public static void setSlotCount(PlayerEntity player, String type, int target) {
        Object handler = handler(player);
        if (handler == null || target < 0) return;
        int current = slotsForType(handler, type);
        if (current == target) return;
        try {
            if (target > current) {
                if (current == 0) {
                    Method unlock = method(handler.getClass(), "unlockSlotType", String.class, int.class,
                            boolean.class, boolean.class);
                    if (unlock != null) unlock.invoke(handler, type, 1, true, false);
                    current = 1;
                }
                Method grow = method(handler.getClass(), "growSlotType", String.class, int.class);
                if (grow != null && target > current) grow.invoke(handler, type, target - current);
            } else {
                Method shrink = method(handler.getClass(), "shrinkSlotType", String.class, int.class);
                if (shrink != null) shrink.invoke(handler, type, current - target);
            }
            Method process = method(handler.getClass(), "processSlots");
            if (process != null) process.invoke(handler);
        } catch (Throwable ignored) {
        }
    }

    public static boolean replace(PlayerEntity player, ItemStack oldStack, ItemStack newStack) {
        Object handler = handler(player);
        if (handler == null) return false;
        Method getCurios = method(handler.getClass(), "getCurios");
        if (getCurios == null) return false;
        try {
            Object map = getCurios.invoke(handler);
            if (!(map instanceof Map)) return false;
            for (Object stacksHandler : ((Map<?, ?>) map).values()) {
                Object stacks = invokeNoArg(stacksHandler, "getStacks");
                if (stacks == null) continue;
                int slots = toInt(invokeNoArg(stacks, "getSlots"));
                for (int i = 0; i < slots; i++) {
                    Object stack = invokeInt(stacks, "getStackInSlot", i);
                    if (!(stack instanceof ItemStack)) continue;
                    ItemStack current = (ItemStack) stack;
                    if (current == oldStack
                            || ItemStack.areItemsEqualIgnoreDurability(current, oldStack)
                            || ItemStack.areItemsEqual(current, oldStack)) {
                        Method set = method(stacks.getClass(), "setStackInSlot", int.class, ItemStack.class);
                        if (set != null) set.invoke(stacks, i, newStack);
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static void enforceSingleLoli(PlayerEntity player) {
        List<ItemStack> lolis = new ArrayList<>();
        for (ItemStack stack : stacks(player)) {
            if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) lolis.add(stack);
        }
        for (int i = 1; i < lolis.size(); i++) {
            ItemStack extra = lolis.get(i).copy();
            if (replace(player, lolis.get(i), ItemStack.EMPTY) && !player.inventory.addItemStackToInventory(extra)) {
                player.dropItem(extra, false);
            }
        }
    }

    public static ItemStack firstLoli(PlayerEntity player) {
        for (ItemStack stack : stacks(player)) {
            if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) return stack;
        }
        return ItemStack.EMPTY;
    }

    /* ---------------- 反射小工具 ---------------- */

    private static Object invokeNoArg(Object owner, String name) {
        if (owner == null) return null;
        Method m = method(owner.getClass(), name);
        try {
            return m == null ? null : m.invoke(owner);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object invokeInt(Object owner, String name, int arg) {
        if (owner == null) return null;
        Method m = method(owner.getClass(), name, int.class);
        try {
            return m == null ? null : m.invoke(owner, arg);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int toInt(Object value) {
        return value instanceof Number ? ((Number) value).intValue() : 0;
    }

    private static Object stacksForType(Object handler, String type) {
        Method m = method(handler.getClass(), "getStacksHandler", String.class);
        if (m == null) return null;
        try {
            Object lazy = m.invoke(handler, type);
            if (lazy == null) return null;
            Method resolve = method(lazy.getClass(), "resolve");
            Object resolved = resolve == null ? lazy : resolve.invoke(lazy);
            Object stacksHandler = resolved instanceof java.util.Optional
                    ? ((java.util.Optional<?>) resolved).orElse(null) : resolved;
            return stacksHandler == null ? null : invokeNoArg(stacksHandler, "getStacks");
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int slotsForType(Object handler, String type) {
        Object stacks = stacksForType(handler, type);
        if (stacks == null) return 0;
        return toInt(invokeNoArg(stacks, "getSlots"));
    }
}
