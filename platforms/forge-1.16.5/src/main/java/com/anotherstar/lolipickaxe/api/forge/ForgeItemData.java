package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.api.ItemData;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.item.ItemStack;

/** Forge 1.16.5 实现：就是默认 NBT 实现，显式提供以便入口统一注入。 */
public final class ForgeItemData implements ItemData {

    public static final ForgeItemData INSTANCE = new ForgeItemData();

    private ForgeItemData() {}

    @Override public CompoundNBT tag(ItemStack stack) { return stack.getTag(); }
    @Override public CompoundNBT editableTag(ItemStack stack) { return stack.getOrCreateTag(); }
    @Override public void setTag(ItemStack stack, CompoundNBT tag) { stack.setTag(tag); }
    @Override public boolean hasTag(ItemStack stack) { return stack.hasTag(); }
}
