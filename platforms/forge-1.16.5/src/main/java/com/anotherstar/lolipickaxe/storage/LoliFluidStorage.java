package com.anotherstar.lolipickaxe.storage;

import net.minecraft.util.registry.Registry;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.util.ResourceLocation;
import net.minecraft.item.ItemStack;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.Fluids;
import net.minecraftforge.fluids.FluidStack;

import java.math.BigInteger;
import net.minecraftforge.registries.ForgeRegistries;

/** 萝莉储物室的液体存储；数量使用 BigInteger，和物品一样不限制到 int。 */
public final class LoliFluidStorage {

    public static final String TAG_FLUIDS = "LoliFluids";
    public static final BigInteger MAX = BigInteger.TEN.pow(1000);

    private LoliFluidStorage() {}

    public static BigInteger amount(ItemStack pickaxe, Fluid fluid) {
        if (pickaxe == null || fluid == null) return BigInteger.ZERO;
        CompoundNBT tag = pickaxe.getTag();
        if (tag == null) return BigInteger.ZERO;
        ListNBT list = tag.getList(TAG_FLUIDS, 10);
        String id = key(fluid);
        for (int i = 0; i < list.size(); i++) {
            CompoundNBT entry = list.getCompound(i);
            if (id.equals(entry.getString("Fluid"))) return read(entry);
        }
        return BigInteger.ZERO;
    }

    /** @return 实际存入量；满仓时可能少于请求值。 */
    public static BigInteger insert(ItemStack pickaxe, FluidStack stack, BigInteger requested) {
        if (pickaxe == null || stack == null || stack.isEmpty() || requested == null || requested.signum() <= 0) {
            return BigInteger.ZERO;
        }
        CompoundNBT tag = pickaxe.getOrCreateTag();
        ListNBT list = tag.getList(TAG_FLUIDS, 10);
        String id = key(stack.getFluid());
        CompoundNBT entry = null;
        for (int i = 0; i < list.size(); i++) {
            if (id.equals(list.getCompound(i).getString("Fluid"))) {
                entry = list.getCompound(i);
                break;
            }
        }
        if (entry == null) {
            entry = new CompoundNBT();
            entry.putString("Fluid", id);
            list.add(entry);
        }
        BigInteger current = read(entry);
        BigInteger space = MAX.subtract(current);
        if (space.signum() <= 0) return BigInteger.ZERO;
        BigInteger move = requested.min(space);
        entry.putString("Amount", current.add(move).toString());
        tag.put(TAG_FLUIDS, list);
        return move;
    }

    public static FluidStack extract(ItemStack pickaxe, Fluid fluid, BigInteger requested) {
        if (pickaxe == null || fluid == null || requested == null || requested.signum() <= 0) return FluidStack.EMPTY;
        CompoundNBT tag = pickaxe.getTag();
        if (tag == null) return FluidStack.EMPTY;
        ListNBT list = tag.getList(TAG_FLUIDS, 10);
        String id = key(fluid);
        for (int i = 0; i < list.size(); i++) {
            CompoundNBT entry = list.getCompound(i);
            if (!id.equals(entry.getString("Fluid"))) continue;
            BigInteger current = read(entry);
            BigInteger take = requested.min(current);
            if (take.signum() <= 0) return FluidStack.EMPTY;
            BigInteger left = current.subtract(take);
            if (left.signum() <= 0) {
                // 抽空就删条目：留下 0 数量的条目会一直占着特殊格，变成永远用不了的死格。
                list.remove(i);
            } else {
                entry.putString("Amount", left.toString());
            }
            tag.put(TAG_FLUIDS, list);
            int amount = take.min(BigInteger.valueOf(Integer.MAX_VALUE)).intValue();
            return new FluidStack(fluid, amount);
        }
        return FluidStack.EMPTY;
    }

    /** 把指定液体移到列表最前，链接方块输出时优先取它。 */
    public static void prioritize(ItemStack pickaxe, Fluid fluid) {
        if (pickaxe == null || fluid == null) return;
        CompoundNBT tag = pickaxe.getTag();
        if (tag == null) return;
        ListNBT list = tag.getList(TAG_FLUIDS, 10);
        String id = key(fluid);
        CompoundNBT found = null;
        for (int i = 0; i < list.size(); i++) {
            if (id.equals(list.getCompound(i).getString("Fluid"))) {
                found = list.getCompound(i).copy();
                list.remove(i);
                break;
            }
        }
        if (found == null) return;
        ListNBT reordered = new ListNBT();
        reordered.add(found);
        for (int i = 0; i < list.size(); i++) reordered.add(list.getCompound(i));
        tag.put(TAG_FLUIDS, reordered);
    }

    /** 取出任意一种已存液体，最多 max mB。 */
    public static FluidStack extractAny(ItemStack pickaxe, int max) {
        if (pickaxe == null || max <= 0) return FluidStack.EMPTY;
        CompoundNBT tag = pickaxe.getTag();
        if (tag == null) return FluidStack.EMPTY;
        ListNBT list = tag.getList(TAG_FLUIDS, 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundNBT entry = list.getCompound(i);
            BigInteger current = read(entry);
            if (current.signum() <= 0) continue;
            Fluid fluid = byKey(entry.getString("Fluid"));
            if (fluid == Fluids.EMPTY) continue;
            BigInteger take = current.min(BigInteger.valueOf(max));
            BigInteger left = current.subtract(take);
            if (left.signum() <= 0) {
                list.remove(i);
            } else {
                entry.putString("Amount", left.toString());
            }
            tag.put(TAG_FLUIDS, list);
            return new FluidStack(fluid, take.intValue());
        }
        return FluidStack.EMPTY;
    }

    private static BigInteger read(CompoundNBT entry) {
        try {
            return new BigInteger(entry.getString("Amount")).max(BigInteger.ZERO).min(MAX);
        } catch (Exception e) {
            return BigInteger.ZERO;
        }
    }

    private static String key(Fluid fluid) {
        ResourceLocation id = Registry.FLUID.getKey(fluid);
        return id == null ? "minecraft:empty" : id.toString();
    }

    public static Fluid byKey(String key) {
        ResourceLocation id = com.anotherstar.lolipickaxe.LoliPickaxe.tryResourceLocation(key);
        Fluid fluid = id == null ? Fluids.EMPTY : net.minecraftforge.registries.ForgeRegistries.FLUIDS.getValue(id);
        return fluid == null ? Fluids.EMPTY : fluid;
    }
}
