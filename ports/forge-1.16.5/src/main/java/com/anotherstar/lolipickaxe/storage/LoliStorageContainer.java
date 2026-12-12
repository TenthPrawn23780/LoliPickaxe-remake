package com.anotherstar.lolipickaxe.storage;

import net.minecraft.inventory.IInventory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

import java.math.BigInteger;

/**
 * 萝莉储藏室的虚拟容器：真实数量用 BigInteger 保存（上限约 1e100），
 * 对外仍返回普通 ItemStack，单格显示/交互上限 127，避免原版 Count(byte) 回绕。
 */
public class LoliStorageContainer implements net.minecraft.inventory.IInventory {

    public static final int DISPLAY_LIMIT = 127;

    private final ItemStack[] prototypes = new ItemStack[PagedPickaxeStorage.SLOTS_PER_PAGE];
    private final BigInteger[] counts = new BigInteger[PagedPickaxeStorage.SLOTS_PER_PAGE];

    public LoliStorageContainer() {
        clearAll();
    }

    public ItemStack prototype(int slot) {
        if (slot < 0 || slot >= prototypes.length) return ItemStack.EMPTY;
        return prototypes[slot];
    }

    public BigInteger count(int slot) {
        if (slot < 0 || slot >= counts.length) return BigInteger.ZERO;
        return counts[slot];
    }

    public void setRaw(int slot, ItemStack prototype, BigInteger count) {
        if (slot < 0 || slot >= prototypes.length) return;
        if (prototype == null || prototype.isEmpty() || count == null || count.signum() <= 0) {
            prototypes[slot] = ItemStack.EMPTY;
            counts[slot] = BigInteger.ZERO;
        } else {
            ItemStack one = prototype.copy();
            one.setCount(1);
            prototypes[slot] = one;
            counts[slot] = count.min(PagedPickaxeStorage.MAX_COUNT);
        }
    }

    public String[] countStrings() {
        String[] out = new String[counts.length];
        for (int i = 0; i < counts.length; i++) out[i] = counts[i].toString();
        return out;
    }

    /**
     * 该格能否接收这叠物品。
     * 空格永远可以；非空格只有在「同一种物品」时才可以——否则原版交换逻辑会拿显示数量
     * （最多 127）换走整格 BigInteger 真实数量，多出来的部分直接被销毁。
     */
    public boolean mayReplace(int slot, ItemStack stack) {
        if (slot < 0 || slot >= prototypes.length || stack == null || stack.isEmpty()) return false;
        if (counts[slot].signum() <= 0 || prototypes[slot].isEmpty()) return true;
        // 源本是 isSameItemSameTags（物品 + NBT 全等）。1.16.5 没有这个组合方法，
        // 必须同时比物品和 NBT；只用 areItemsEqualIgnoreDurability 会忽略 NBT，
        // 把「同一种但升级不同的萝莉」误判成同一件，导致互相覆盖。
        return ItemStack.areItemsEqual(prototypes[slot], stack)
                && ItemStack.areItemStackTagsEqual(prototypes[slot], stack);
    }

    @Override
    public int getSizeInventory() {
        return PagedPickaxeStorage.SLOTS_PER_PAGE;
    }

    @Override
    public boolean isEmpty() {
        for (BigInteger count : counts) if (count.signum() > 0) return false;
        return true;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        if (slot < 0 || slot >= counts.length) return ItemStack.EMPTY;
        if (counts[slot].signum() <= 0 || prototypes[slot].isEmpty()) return ItemStack.EMPTY;
        ItemStack out = prototypes[slot].copy();
        out.setCount(counts[slot].min(BigInteger.valueOf(DISPLAY_LIMIT)).intValue());
        return out;
    }

    @Override
    public ItemStack decrStackSize(int slot, int amount) {
        if (slot < 0 || slot >= counts.length || amount <= 0) return ItemStack.EMPTY;
        if (counts[slot].signum() <= 0 || prototypes[slot].isEmpty()) return ItemStack.EMPTY;
        BigInteger take = BigInteger.valueOf(amount).min(counts[slot]);
        counts[slot] = counts[slot].subtract(take);
        ItemStack out = prototypes[slot].copy();
        out.setCount(take.intValue());
        if (counts[slot].signum() <= 0) {
            counts[slot] = BigInteger.ZERO;
            prototypes[slot] = ItemStack.EMPTY;
        }
        return out;
    }

    @Override
    public ItemStack removeStackFromSlot(int slot) {
        ItemStack out = getStackInSlot(slot);
        if (!out.isEmpty()) {
            prototypes[slot] = ItemStack.EMPTY;
            counts[slot] = BigInteger.ZERO;
        }
        return out;
    }

    @Override
    public void setInventorySlotContents(int slot, ItemStack stack) {
        if (slot < 0 || slot >= counts.length) return;
        if (stack.isEmpty()) {
            prototypes[slot] = ItemStack.EMPTY;
            counts[slot] = BigInteger.ZERO;
            return;
        }
        // 对外显示上限就是 DISPLAY_LIMIT；超过它的 Count 只可能来自异常数据，钳掉避免凭空放大真实数量。
        int incoming = Math.max(1, Math.min(stack.getCount(), DISPLAY_LIMIT));
        if (prototypes[slot].isEmpty()) {
            ItemStack one = stack.copy();
            one.setCount(1);
            prototypes[slot] = one;
            counts[slot] = BigInteger.valueOf(incoming);
        } else if (ItemStack.areItemsEqualIgnoreDurability(prototypes[slot], stack)) {
            // Slot#set 传入的是“新的显示数量”，真实数量只补差额，避免覆盖大数量。
            int shown = counts[slot].min(BigInteger.valueOf(DISPLAY_LIMIT)).intValue();
            int delta = incoming - shown;
            if (delta != 0) {
                counts[slot] = counts[slot].add(BigInteger.valueOf(delta));
                if (counts[slot].signum() <= 0) {
                    counts[slot] = BigInteger.ZERO;
                    prototypes[slot] = ItemStack.EMPTY;
                } else {
                    counts[slot] = counts[slot].min(PagedPickaxeStorage.MAX_COUNT);
                }
            }
        } else {
            ItemStack one = stack.copy();
            one.setCount(1);
            prototypes[slot] = one;
            counts[slot] = BigInteger.valueOf(incoming);
        }
    }

    @Override
    public void markDirty() {
    }

    @Override
    public boolean isUsableByPlayer(PlayerEntity player) {
        return true;
    }

    @Override
    public void clear() {
        clearAll();
    }

    public void clearAll() {
        java.util.Arrays.fill(prototypes, ItemStack.EMPTY);
        java.util.Arrays.fill(counts, BigInteger.ZERO);
    }
}
