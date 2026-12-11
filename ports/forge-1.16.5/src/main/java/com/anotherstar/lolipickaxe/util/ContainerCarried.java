package com.anotherstar.lolipickaxe.util;

import net.minecraft.inventory.container.Container;
import net.minecraft.item.ItemStack;

/**
 * 光标物品（carried）访问兼容层。
 *
 * <p>1.16.5 官方映射下 Container 没有 getCarried()/setCarried() 方法，
 * 光标物品由字段持有。这里反射找到该字段并缓存，避免每次点击重复扫描。</p>
 */
public final class ContainerCarried {

    private static java.lang.reflect.Field field;
    private static boolean resolved;

    private ContainerCarried() {}

    @SuppressWarnings("unchecked")
    public static ItemStack get(Container container) {
        java.lang.reflect.Field f = field();
        if (f == null) return ItemStack.EMPTY;
        try {
            ItemStack stack = (ItemStack) f.get(container);
            return stack == null ? ItemStack.EMPTY : stack;
        } catch (IllegalAccessException e) {
            return ItemStack.EMPTY;
        }
    }

    public static void set(Container container, ItemStack stack) {
        java.lang.reflect.Field f = field();
        if (f == null) return;
        try {
            f.set(container, stack);
        } catch (IllegalAccessException ignored) {
            // 光标同步失败不影响容器逻辑，下一帧客户端会纠正。
        }
    }

    private static java.lang.reflect.Field field() {
        if (resolved) return field;
        resolved = true;
        try {
            for (java.lang.reflect.Field f : Container.class.getDeclaredFields()) {
                if (f.getType() == ItemStack.class) {
                    f.setAccessible(true);
                    field = f;
                    break;
                }
            }
        } catch (Throwable ignored) {
            field = null;
        }
        return field;
    }
}
