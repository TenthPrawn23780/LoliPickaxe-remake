package com.anotherstar.lolipickaxe.core;

import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** 两把镐的 13 项等级，直接挂在 NBT 根上；缺键 = 没装。 */
public final class LoliPickaxeLevels {

    public static final String TAG_PAGES = "Pages";
    public static final String TAG_BLACKLIST = "Blacklist";

    private LoliPickaxeLevels() {}

    public static String key(UpgradeType type) { return type.nbtKey; }

    /**
     * 读取某项升级的级数。
     * 存档被改坏 / 被其它模组写脏时（负数、超过 maxLevel、类型不对），
     * 一律收回 0..maxLevel，避免后面的数值公式算出 Infinity / NaN。
     */
    public static int get(ItemStack stack, UpgradeType type) {
        if (stack == null || stack.isEmpty() || type == null) return 0;
        // 氪金萝莉恒为满级：主手持有设计上拥有全部升级加成。
        // 正常合成的氪金萝莉已写入满级 NBT（本段无影响）；创造栏/命令/缺 NBT 的
        // 氪金萝莉在这里补齐，避免「主手持氪金萝莉却检测不到、加成消失」。
        if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) return type.maxLevel;
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack);
        if (tag == null) return 0;
        int level = tag.getInt(key(type));
        if (level <= 0) return 0;
        return Math.min(level, type.maxLevel);
    }

    public static boolean has(ItemStack stack, UpgradeType type) {
        if (stack == null || stack.isEmpty() || type == null) return false;
        // 与 get() 语义一致：氪金萝莉视为已装全部升级，避免「get 满级但 has false」的误判。
        if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem) return true;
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
        tag.putInt(key(type), Math.min(level, type.maxLevel));
        com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(out, tag);
        return out;
    }
}
