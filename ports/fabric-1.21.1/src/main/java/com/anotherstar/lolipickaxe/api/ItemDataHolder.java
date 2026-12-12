package com.anotherstar.lolipickaxe.api;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** 物品数据实现的注入点；1.21.1 默认用 DataComponents.CUSTOM_DATA 承载原 CompoundTag。 */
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

    /**
     * 1.21.1 默认实现：DataComponents.CUSTOM_DATA 内部仍是 CompoundTag，
     * 所以 1.20.1 存档里的 NBT 结构（等级、伤害储存、储物页等）可以原样复用。
     * editableTag() 返回副本，调用方修改后必须显式 setTag() 写回。
     */
    private static final class NbtItemData implements ItemData {
        @Override public CompoundTag tag(ItemStack stack) {
            if (stack == null) return null;
            CustomData data = stack.get(DataComponents.CUSTOM_DATA);
            return data == null ? null : data.copyTag();
        }
        @Override public CompoundTag editableTag(ItemStack stack) {
            if (stack == null) return new CompoundTag();
            CustomData data = stack.get(DataComponents.CUSTOM_DATA);
            return data == null ? new CompoundTag() : data.copyTag();
        }
        @Override public void setTag(ItemStack stack, CompoundTag tag) {
            if (stack == null) return;
            if (tag == null || tag.isEmpty()) {
                stack.remove(DataComponents.CUSTOM_DATA);
            } else {
                stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            }
        }
        @Override public boolean hasTag(ItemStack stack) {
            return stack != null && stack.has(DataComponents.CUSTOM_DATA);
        }
    }

}
