package com.anotherstar.lolipickaxe.storage;

import mekanism.api.chemical.gas.Gas;
import mekanism.api.chemical.gas.GasStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

import java.math.BigInteger;

/** 储物室的气体存储（Mekanism 化学气体），结构与液体一致。 */
public final class LoliGasStorage {

    public static final String TAG_GASES = "LoliGases";
    public static final BigInteger MAX = BigInteger.TEN.pow(1000);

    private LoliGasStorage() {}

    public static long insert(net.minecraft.world.item.ItemStack pickaxe, GasStack stack) {
        if (pickaxe == null || stack == null || stack.isEmpty()) return 0L;
        CompoundTag tag = pickaxe.getOrCreateTag();
        ListTag list = tag.getList(TAG_GASES, 10);
        String id = stack.getTypeRegistryName().toString();
        CompoundTag entry = null;
        for (int i = 0; i < list.size(); i++) {
            if (id.equals(list.getCompound(i).getString("Gas"))) { entry = list.getCompound(i); break; }
        }
        if (entry == null) { entry = new CompoundTag(); entry.putString("Gas", id); list.add(entry); }
        BigInteger current = read(entry);
        BigInteger space = MAX.subtract(current);
        if (space.signum() <= 0) return 0L;
        BigInteger move = BigInteger.valueOf(stack.getAmount()).min(space);
        entry.putString("Amount", current.add(move).toString());
        tag.put(TAG_GASES, list);
        return move.longValue();
    }

    /** 把指定气体移到列表最前，链接方块输出时优先取它。 */
    public static void prioritize(net.minecraft.world.item.ItemStack pickaxe, String id) {
        if (pickaxe == null || id == null) return;
        CompoundTag tag = pickaxe.getTag();
        if (tag == null) return;
        ListTag list = tag.getList(TAG_GASES, 10);
        CompoundTag found = null;
        for (int i = 0; i < list.size(); i++) {
            if (id.equals(list.getCompound(i).getString("Gas"))) {
                found = list.getCompound(i).copy();
                list.remove(i);
                break;
            }
        }
        if (found == null) return;
        ListTag reordered = new ListTag();
        reordered.add(found);
        for (int i = 0; i < list.size(); i++) reordered.add(list.getCompound(i));
        tag.put(TAG_GASES, reordered);
    }

    public static GasStack extractAny(net.minecraft.world.item.ItemStack pickaxe, long max) {
        if (pickaxe == null || max <= 0) return GasStack.EMPTY;
        CompoundTag tag = pickaxe.getTag();
        if (tag == null) return GasStack.EMPTY;
        ListTag list = tag.getList(TAG_GASES, 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            BigInteger current = read(entry);
            if (current.signum() <= 0) continue;
            Gas gas = byKey(entry.getString("Gas"));
            if (gas == null) continue;
            BigInteger take = current.min(BigInteger.valueOf(max));
            BigInteger left = current.subtract(take);
            if (left.signum() <= 0) {
                // 抽空就删条目，避免 0 数量条目长期占用特殊格。
                list.remove(i);
            } else {
                entry.putString("Amount", left.toString());
            }
            tag.put(TAG_GASES, list);
            return new GasStack(gas, take.longValue());
        }
        return GasStack.EMPTY;
    }

    /** 读取全部气体条目，用于储物室界面显示。 */
    public static java.util.List<GasStack> list(net.minecraft.world.item.ItemStack pickaxe) {
        java.util.List<GasStack> out = new java.util.ArrayList<>();
        if (pickaxe == null) return out;
        CompoundTag tag = pickaxe.getTag();
        if (tag == null) return out;
        ListTag list = tag.getList(TAG_GASES, 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            Gas gas = byKey(entry.getString("Gas"));
            if (gas == null) continue;
            BigInteger amount = read(entry);
            if (amount.signum() <= 0) continue;
            out.add(new GasStack(gas, amount.min(BigInteger.valueOf(Long.MAX_VALUE)).longValue()));
        }
        return out;
    }

    private static BigInteger read(CompoundTag entry) {
        try {
            return new BigInteger(entry.getString("Amount")).max(BigInteger.ZERO).min(MAX);
        } catch (Exception e) {
            return BigInteger.ZERO;
        }
    }

    private static Gas byKey(String key) {
        var id = net.minecraft.resources.ResourceLocation.tryParse(key);
        if (id == null) return null;
        Gas gas = mekanism.api.MekanismAPI.gasRegistry().getValue(id);
        return gas == null || gas == mekanism.api.MekanismAPI.EMPTY_GAS ? null : gas;
    }
}
