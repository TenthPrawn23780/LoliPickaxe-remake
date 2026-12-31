package com.anotherstar.lolipickaxe.api;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * 1.21.x 的 ItemData 实现：用 DataComponents.CUSTOM_DATA 承载原有 CompoundTag。
 *
 * <p>数据结构与 1.20.1 的 NBT **完全一致**（CUSTOM_DATA 内部就是 CompoundTag），
 * 所以升级等级、伤害储存、储物页等存档可以无损迁移。
 * Forge / NeoForge / Fabric 1.21.x 共用这一份实现。</p>
 */
public final class DataComponentItemData implements ItemData {

    public static final DataComponentItemData INSTANCE = new DataComponentItemData();

    private DataComponentItemData() {}

    @Override
    public CompoundTag tag(ItemStack stack) {
        if (stack == null) return null;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? null : data.copyTag();
    }

    @Override
    public CompoundTag editableTag(ItemStack stack) {
        if (stack == null) return new CompoundTag();
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? new CompoundTag() : data.copyTag();
    }

    @Override
    public void setTag(ItemStack stack, CompoundTag tag) {
        if (stack == null) return;
        if (tag == null || tag.isEmpty()) {
            stack.remove(DataComponents.CUSTOM_DATA);
        } else {
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
    }

    @Override
    public boolean hasTag(ItemStack stack) {
        return stack != null && stack.has(DataComponents.CUSTOM_DATA);
    }
}
