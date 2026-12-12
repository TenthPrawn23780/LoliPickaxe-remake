package com.anotherstar.lolipickaxe.storage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

import java.math.BigDecimal;

/** 储物室热量存储（单位按 Mekanism 热量单位），与液体/气体一样放在萝莉 NBT。 */
public final class LoliHeatStorage {

    public static final String TAG_HEAT = "LoliHeat";
    public static final BigDecimal MAX = BigDecimal.TEN.pow(1000);

    private LoliHeatStorage() {}

    public static BigDecimal amount(ItemStack pickaxe) {
        if (pickaxe == null) return BigDecimal.ZERO;
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(pickaxe);
        if (tag == null || !tag.contains(TAG_HEAT)) return BigDecimal.ZERO;
        try {
            return new BigDecimal(tag.getString(TAG_HEAT)).max(BigDecimal.ZERO).min(MAX);
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }

    public static double insert(ItemStack pickaxe, double requested) {
        if (pickaxe == null || requested <= 0.0D) return 0.0D;
        BigDecimal current = amount(pickaxe);
        BigDecimal space = MAX.subtract(current);
        if (space.signum() <= 0) return 0.0D;
        BigDecimal move = BigDecimal.valueOf(requested).min(space);
        net.minecraft.nbt.CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(pickaxe);
        tag.putString(TAG_HEAT, current.add(move).toString());
        com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(pickaxe, tag);
        return move.doubleValue();
    }

    public static double extract(ItemStack pickaxe, double requested) {
        if (pickaxe == null || requested <= 0.0D) return 0.0D;
        BigDecimal current = amount(pickaxe);
        BigDecimal move = BigDecimal.valueOf(requested).min(current);
        if (move.signum() <= 0) return 0.0D;
        net.minecraft.nbt.CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(pickaxe);
        tag.putString(TAG_HEAT, current.subtract(move).toString());
        com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(pickaxe, tag);
        return move.doubleValue();
    }
}
