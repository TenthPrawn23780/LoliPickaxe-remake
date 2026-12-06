package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.api.ItemData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** 1.20.1 Forge 实现：就是默认 NBT 实现，显式提供以便入口统一注入。 */
public final class ForgeItemData implements ItemData {

    public static final ForgeItemData INSTANCE = new ForgeItemData();

    private ForgeItemData() {}

    @Override public CompoundTag tag(ItemStack stack) { return com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack); }
    @Override public CompoundTag editableTag(ItemStack stack) { return com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(stack); }
    @Override public void setTag(ItemStack stack, CompoundTag tag) { stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag)); }
    @Override public boolean hasTag(ItemStack stack) { return stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA); }
}
