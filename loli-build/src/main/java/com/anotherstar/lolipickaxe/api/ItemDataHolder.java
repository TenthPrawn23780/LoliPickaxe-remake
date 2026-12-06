package com.anotherstar.lolipickaxe.api;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** 物品数据实现的注入点；默认用 1.20.1 的 NBT 实现。 */
public final class ItemDataHolder {

    private static volatile ItemData instance = NBT_ITEM_DATA;

    private ItemDataHolder() {}

    public static void install(ItemData impl) {
        if (impl != null) instance = impl;
    }

    public static ItemData get() { return instance; }

    /** 1.20.1 默认实现：直接走 ItemStack 的 NBT。 */
    private static final ItemData NBT_ITEM_DATA = new ItemData() {
        @Override public CompoundTag tag(ItemStack stack) { return stack.getTag(); }
        @Override public CompoundTag editableTag(ItemStack stack) { return stack.getOrCreateTag(); }
        @Override public void setTag(ItemStack stack, CompoundTag tag) { stack.setTag(tag); }
        @Override public boolean hasTag(ItemStack stack) { return stack.hasTag(); }
    };
}
