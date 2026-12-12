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

    /** 1.21.x 默认实现：DataComponents.CUSTOM_DATA；1.20.1 的 NBT 逻辑由 CUSTOM_DATA 内的 CompoundTag 承载。 */
    private static final class NbtItemData implements ItemData {
        @Override public CompoundTag tag(ItemStack stack) {
            if (stack == null) return null;
            var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            return data == null ? null : data.copyTag();
        }
        @Override public CompoundTag editableTag(ItemStack stack) {
            if (stack == null) return new CompoundTag();
            var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            return data == null ? new CompoundTag() : data.copyTag();
        }
        @Override public void setTag(ItemStack stack, CompoundTag tag) {
            if (stack == null) return;
            if (tag == null || tag.isEmpty()) stack.remove(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            else stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                    net.minecraft.world.item.component.CustomData.of(tag));
        }
        @Override public boolean hasTag(ItemStack stack) {
            return stack != null && stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        }
    }

}
