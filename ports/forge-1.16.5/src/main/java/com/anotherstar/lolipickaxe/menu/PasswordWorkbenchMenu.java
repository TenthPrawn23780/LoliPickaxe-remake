package com.anotherstar.lolipickaxe.menu;

import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.container.Container;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.ItemStack;

/** 密码工作台：9 格输入 + 1 格输出。 */
public class PasswordWorkbenchMenu extends Container {

    public static final int INPUT_SLOTS = 9;
    public static final int RESULT_SLOT = 9;

    private final Inventory input = new Inventory(INPUT_SLOTS);
    private final Inventory result = new Inventory(1);
    private final BlockPos pos;

    public PasswordWorkbenchMenu(int id, PlayerInventory inventory) {
        this(id, inventory, BlockPos.ZERO);
    }

    public PasswordWorkbenchMenu(int id, PlayerInventory inventory, BlockPos pos) {
        super(ModMenus.PASSWORD_WORKBENCH.get(), id);
        this.pos = pos;
        for (int i = 0; i < INPUT_SLOTS; i++) {
            addSlot(new Slot(input, i, 30 + (i % 3) * 18, 17 + (i / 3) * 18));
        }
        addSlot(new Slot(result, 0, 124, 35) {
            @Override public boolean isItemValid(ItemStack stack) { return false; }
        });
        ModMenus.addPlayerSlots(this::addSlot, inventory, 84);
    }

    public BlockPos pos() { return pos; }

    @Override public boolean canInteractWith(PlayerEntity player) { return true; }

    /**
     * 这个界面没有对应的方块实体，输入格只存在于菜单对象里：
     * 关闭时必须把东西还给玩家，否则放进合成格的物品会随菜单一起消失。
     */
    @Override
    public void onContainerClosed(PlayerEntity player) {
        super.onContainerClosed(player);
        if (player.world.isRemote) return;
        for (int i = 0; i < INPUT_SLOTS; i++) {
            ItemStack stack = input.removeStackFromSlot(i);
            if (stack.isEmpty()) continue;
            if (!player.inventory.addItemStackToInventory(stack)) player.dropItem(stack, false);
        }
        input.markDirty();
    }

    /** 输入格 <-> 背包；输出格（第 9 格）永远不参与快速移动。 */
    @Override
    public ItemStack transferStackInSlot(PlayerEntity player, int index) {
        if (index < 0 || index >= this.inventorySlots.size()) return ItemStack.EMPTY;
        if (index == RESULT_SLOT) return ItemStack.EMPTY;
        Slot slot = this.inventorySlots.get(index);
        if (slot == null || !slot.getHasStack()) return ItemStack.EMPTY;
        ItemStack original = slot.getStack().copy();
        boolean moved;
        if (index < INPUT_SLOTS) {
            moved = this.mergeItemStack(slot.getStack(), RESULT_SLOT + 1, this.inventorySlots.size(), true);
        } else {
            moved = this.mergeItemStack(slot.getStack(), 0, INPUT_SLOTS, false);
        }
        if (!moved) return ItemStack.EMPTY;
        if (slot.getStack().isEmpty()) slot.putStack(ItemStack.EMPTY); else slot.onSlotChanged();
        return original;
    }
}
