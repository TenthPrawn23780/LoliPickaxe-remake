package com.anotherstar.lolipickaxe.core;

import net.minecraft.item.ItemStack;

/**
 * {@code ItemStack#copyWithCount(int)} 的 1.16.5 等价实现。
 *
 * <p>1.20.1 的 {@code copyWithCount(n)} 是「复制一份并把数量改成 n」；
 * 1.16.5 没有这个方法，只能 {@code copy()} 之后再 {@code setCount(n)}。
 * 收敛到一个工具方法，语义与源本一致（数量为 0 或空栈返回空栈）。</p>
 */
public final class StackCounts {

    /** 复制并把数量设为 count；空栈或 count <= 0 返回 {@link ItemStack#EMPTY}。 */
    public static ItemStack withCount(ItemStack stack, int count) {
        if (stack == null || stack.isEmpty() || count <= 0) return ItemStack.EMPTY;
        ItemStack copy = stack.copy();
        copy.setCount(count);
        return copy;
    }

    private StackCounts() {}
}
