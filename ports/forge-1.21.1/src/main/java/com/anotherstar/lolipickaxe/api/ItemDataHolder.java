package com.anotherstar.lolipickaxe.api;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** 物品数据实现的注入点；默认用 1.20.1 的 NBT 实现。 */
public final class ItemDataHolder {

    private static volatile ItemData instance;

    private ItemDataHolder() {}

    public static void install(ItemData impl) {
        if (impl != null) instance = impl;
    }

    public static ItemData get() {
        ItemData current = instance;
        if (current != null) return current;
        synchronized (ItemDataHolder.class) {
            if (instance == null) instance = new NbtItemData();
            return instance;
        }
    }

    /** 1.20.1 默认实现：直接走 ItemStack 的 NBT。 */
    private static final class NbtItemData implements ItemData {
        @Override public CompoundTag tag(ItemStack stack) { return com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack); }
        @Override public CompoundTag editableTag(ItemStack stack) { return com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(stack); }
        @Override public void setTag(ItemStack stack, CompoundTag tag) { com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(stack, tag); }
        @Override public boolean hasTag(ItemStack stack) { return com.anotherstar.lolipickaxe.api.ItemDataHolder.get().hasTag(stack); }
    }

}
