package com.anotherstar.lolipickaxe.storage;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/**
 * 储物室的液体视图：每种液体占一格，对外显示为对应的桶物品，
 * 单格容量默认 10000 mB，并随堆叠上限配置放大。
 */
public class LoliFluidContainer implements Container {

    public static final int SLOTS = 9;
    public static final int BASE_CAPACITY = 10000;

    private final List<Fluid> fluids = new ArrayList<>();
    private final List<BigInteger> amounts = new ArrayList<>();
    private ItemStack pickaxe = ItemStack.EMPTY;

    public static int capacity() {
        int limit = Math.max(1, com.anotherstar.lolipickaxe.config.LoliConfig.loliPickaxeSlotStackLimit);
        return BASE_CAPACITY * Math.max(1, limit / 64);
    }

    public void bind(ItemStack pickaxe) {
        this.pickaxe = pickaxe;
        reload();
    }

    public void reload() {
        fluids.clear();
        amounts.clear();
        if (pickaxe.isEmpty()) return;
        CompoundTag tag = pickaxe.getTag();
        if (tag == null) return;
        ListTag list = tag.getList(LoliFluidStorage.TAG_FLUIDS, 10);
        for (int i = 0; i < list.size() && fluids.size() < SLOTS; i++) {
            CompoundTag entry = list.getCompound(i);
            Fluid fluid = LoliFluidStorage.byKey(entry.getString("Fluid"));
            if (fluid == Fluids.EMPTY) continue;
            BigInteger amount;
            try {
                amount = new BigInteger(entry.getString("Amount"));
            } catch (Exception e) {
                continue;
            }
            if (amount.signum() <= 0) continue;
            fluids.add(fluid);
            amounts.add(amount);
        }
    }

    public Fluid fluid(int slot) {
        return slot >= 0 && slot < fluids.size() ? fluids.get(slot) : Fluids.EMPTY;
    }

    public BigInteger amount(int slot) {
        return slot >= 0 && slot < amounts.size() ? amounts.get(slot) : BigInteger.ZERO;
    }

    /** 直接写回萝莉 NBT。 */
    public void flush() {
        if (pickaxe.isEmpty()) return;
        CompoundTag tag = pickaxe.getOrCreateTag();
        ListTag list = new ListTag();
        for (int i = 0; i < fluids.size(); i++) {
            BigInteger amount = amounts.get(i);
            if (amount.signum() <= 0) continue;
            CompoundTag entry = new CompoundTag();
            entry.putString("Fluid", BuiltInRegistries.FLUID.getKey(fluids.get(i)).toString());
            entry.putString("Amount", amount.toString());
            list.add(entry);
        }
        tag.put(LoliFluidStorage.TAG_FLUIDS, list);
    }

    /** 取出 1000 mB 装进桶；返回是否成功。 */
    public boolean fillBucket(int slot, Player player) {
        BigInteger amount = amount(slot);
        if (amount.compareTo(BigInteger.valueOf(1000)) < 0) return false;
        Fluid fluid = fluid(slot);
        ItemStack bucket = new ItemStack(fluid.getBucket());
        if (bucket.isEmpty() || bucket.getItem() == Items.AIR) return false;
        if (!player.getInventory().add(bucket)) player.drop(bucket, false);
        amounts.set(slot, amount.subtract(BigInteger.valueOf(1000)));
        flush();
        reload();
        return true;
    }

    /** 用装液体的桶倒回 1000 mB。 */
    public boolean drainBucket(int slot, ItemStack carried, Player player) {
        if (!(carried.getItem() instanceof net.minecraft.world.item.BucketItem bucketItem)) return false;
        Fluid fluid = bucketItem.getFluid();
        if (fluid == Fluids.EMPTY) return false;
        if (slot >= SLOTS) return false;
        int index = fluids.indexOf(fluid);
        if (index < 0) {
            if (fluids.size() >= SLOTS) return false;
            fluids.add(fluid);
            amounts.add(BigInteger.ZERO);
            index = fluids.size() - 1;
        }
        BigInteger space = BigInteger.valueOf(capacity()).subtract(amounts.get(index));
        if (space.signum() < 1000) return false;
        amounts.set(index, amounts.get(index).add(BigInteger.valueOf(1000)));
        flush();
        reload();
        ItemStack empty = new ItemStack(Items.BUCKET);
        if (!player.getInventory().add(empty)) player.drop(empty, false);
        return true;
    }

    @Override public int getContainerSize() { return SLOTS; }

    @Override public boolean isEmpty() { return fluids.isEmpty(); }

    @Override
    public ItemStack getItem(int slot) {
        if (slot < 0 || slot >= fluids.size()) return ItemStack.EMPTY;
        ItemStack bucket = new ItemStack(fluids.get(slot).getBucket());
        return bucket.isEmpty() ? ItemStack.EMPTY : bucket;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot < 0 || slot >= fluids.size()) return ItemStack.EMPTY;
        amounts.set(slot, BigInteger.ZERO);
        flush();
        reload();
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) { return removeItem(slot, 1); }

    @Override public void setItem(int slot, ItemStack stack) { }

    @Override public void setChanged() { }

    @Override public boolean stillValid(Player player) { return true; }

    @Override
    public void clearContent() {
        fluids.clear();
        amounts.clear();
    }
}
