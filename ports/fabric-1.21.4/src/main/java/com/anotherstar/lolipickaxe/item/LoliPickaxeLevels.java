package com.anotherstar.lolipickaxe.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** 两把镐的 13 项等级，直接挂在 NBT 根上；缺键 = 没装。 */
public final class LoliPickaxeLevels {

    public static final String TAG_PAGES = "Pages";
    public static final String TAG_BLACKLIST = "Blacklist";

    private LoliPickaxeLevels() {}

    public static String key(UpgradeType type) { return type.nbtKey; }

    public static int get(ItemStack stack, UpgradeType type) {
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack);
        return tag == null ? 0 : tag.getInt(key(type));
    }

    public static boolean has(ItemStack stack, UpgradeType type) {
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack);
        return tag != null && tag.contains(key(type));
    }

    public static ItemStack set(ItemStack stack, UpgradeType type, int level) {
        ItemStack out = stack.copy();
        if (level <= 0) {
            CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(out);
            if (tag != null) {
                tag.remove(key(type));
                com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(out, tag);
            }
            return out;
        }
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(out);
        tag.putInt(key(type), level);
        com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(out, tag);
        return out;
    }
}
