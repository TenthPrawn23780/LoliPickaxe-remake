package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.api.ItemData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** 1.21.1 Forge 实现：NBT 已由 DataComponents.CUSTOM_DATA 承载。 */
public final class ForgeItemData implements ItemData {

    public static final ForgeItemData INSTANCE = new ForgeItemData();

    private ForgeItemData() {}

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
        if (tag == null || tag.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA);
        else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    @Override public boolean hasTag(ItemStack stack) {
        return stack != null && stack.has(DataComponents.CUSTOM_DATA);
    }
}
