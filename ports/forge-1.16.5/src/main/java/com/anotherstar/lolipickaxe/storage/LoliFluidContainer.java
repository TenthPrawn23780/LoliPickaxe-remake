package com.anotherstar.lolipickaxe.storage;

import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/**
 * 储物室的液体视图：每种液体占一格，格子内显示液体本身（不显示桶），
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
        // 用 long 计算再钳制：配置被手改成极大值时，int 乘法会溢出成负数，罐容量会变成负数。
        long value = (long) BASE_CAPACITY * Math.max(1, limit / 64);
        return (int) Math.min(Integer.MAX_VALUE, value);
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

    public int size() { return fluids.size(); }

    public String[] ids() {
        String[] out = new String[fluids.size()];
        for (int i = 0; i < fluids.size(); i++) out[i] = Registry.FLUID.getKey(fluids.get(i)).toString();
        return out;
    }

    public String[] amounts() {
        String[] out = new String[amounts.size()];
        for (int i = 0; i < amounts.size(); i++) out[i] = amounts.get(i).toString();
        return out;
    }

    /** 客户端用：直接覆盖显示数据，不回写 NBT。 */
    public void setFrom(String[] ids, String[] amounts) {
        fluids.clear();
        this.amounts.clear();
        if (ids == null) return;
        for (int i = 0; i < ids.length && i < SLOTS; i++) {
            Fluid fluid = LoliFluidStorage.byKey(ids[i]);
            if (fluid == Fluids.EMPTY) continue;
            BigInteger amount;
            try {
                amount = amounts != null && i < amounts.length ? new BigInteger(amounts[i]) : BigInteger.ZERO;
            } catch (Exception e) {
                amount = BigInteger.ZERO;
            }
            if (amount.signum() <= 0) continue;
            fluids.add(fluid);
            this.amounts.add(amount);
        }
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
            entry.putString("Fluid", Registry.FLUID.getKey(fluids.get(i)).toString());
            entry.putString("Amount", amount.toString());
            list.add(entry);
        }
        tag.put(LoliFluidStorage.TAG_FLUIDS, list);
    }

    /** 桶操作结果（纯数据）。由 Java 16 记录类型降级为等价 final 类，保留同名访问器。 */
    public static final class BucketResult {
        private final ItemStack carried;
        private final boolean success;

        public BucketResult(ItemStack carried, boolean success) {
            this.carried = carried;
            this.success = success;
        }

        public ItemStack carried() { return carried; }
        public boolean success() { return success; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof BucketResult)) return false;
            BucketResult other = (BucketResult) o;
            return success == other.success && java.util.Objects.equals(carried, other.carried);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(carried, success);
        }

        @Override
        public String toString() {
            return "BucketResult[carried=" + carried + ", success=" + success + "]";
        }
    }

    /** 空桶取液：消耗一个空桶；光标只剩一个时直接把光标换成液体桶。 */
    public BucketResult fillBucketResult(int slot, ItemStack carried, Player player) {
        if (carried.isEmpty() || carried.getItem() != Items.BUCKET) return new BucketResult(carried, false);
        BigInteger amount = amount(slot);
        if (amount.compareTo(BigInteger.valueOf(1000)) < 0) return new BucketResult(carried, false);
        Fluid fluid = fluid(slot);
        ItemStack filled = new ItemStack(fluid.getBucket());
        if (filled.isEmpty() || filled.getItem() == Items.AIR) return new BucketResult(carried, false);

        ItemStack result = carried.copy();
        result.shrink(1);
        if (result.isEmpty()) {
            result = filled;
        } else if (!player.inventory.add(filled)) {
            player.drop(filled, false);
        }
        amounts.set(slot, amount.subtract(BigInteger.valueOf(1000)));
        flush();
        reload();
        return new BucketResult(result, true);
    }

    /** 液体桶倒回：光标只剩一个时直接把光标换成空桶。 */
    public BucketResult drainBucketResult(int slot, ItemStack carried, Player player) {
        if (!(carried.getItem() instanceof net.minecraft.world.item.BucketItem)) {
            return new BucketResult(carried, false);
        }
        // 1.16.5 的 BucketItem 没有公开 getFluid()，用 Forge 的 FluidUtil 读取容器内容。
        Fluid fluid = FluidUtil.getFluidContained(carried)
                .map(FluidStack::getFluid).orElse(Fluids.EMPTY);
        if (fluid == Fluids.EMPTY || slot >= SLOTS) return new BucketResult(carried, false);
        int index = fluids.indexOf(fluid);
        if (index < 0) {
            if (fluids.size() >= SLOTS) return new BucketResult(carried, false);
            fluids.add(fluid);
            amounts.add(BigInteger.ZERO);
            index = fluids.size() - 1;
        }
        BigInteger space = BigInteger.valueOf(capacity()).subtract(amounts.get(index));
        if (space.signum() < 1000) return new BucketResult(carried, false);

        ItemStack result = carried.copy();
        result.shrink(1);
        ItemStack empty = new ItemStack(Items.BUCKET);
        if (result.isEmpty()) {
            result = empty;
        } else if (!player.inventory.add(empty)) {
            player.drop(empty, false);
        }
        amounts.set(index, amounts.get(index).add(BigInteger.valueOf(1000)));
        flush();
        reload();
        return new BucketResult(result, true);
    }

    @Override public int getContainerSize() { return SLOTS; }

    @Override public boolean isEmpty() { return fluids.isEmpty(); }

    @Override
    public ItemStack getItem(int slot) {
        // 液体格由界面单独绘制液体纹理，不返回桶物品，避免显示桶图标或误给桶。
        return ItemStack.EMPTY;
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

    // 1.16.5 的 Container 没有 clearContent()，本类只把它当内部方法使用。
    public void clearContent() {
        fluids.clear();
        amounts.clear();
    }
}
