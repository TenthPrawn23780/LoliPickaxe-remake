package com.anotherstar.lolipickaxe.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 密码工作台：9 格输入 + 1 格输出。 */
public class PasswordWorkbenchMenu extends AbstractContainerMenu {

    private final SimpleContainer input = new SimpleContainer(9);
    private final SimpleContainer result = new SimpleContainer(1);
    private final BlockPos pos;

    public PasswordWorkbenchMenu(int id, Inventory inventory) {
        this(id, inventory, BlockPos.ZERO);
    }

    public PasswordWorkbenchMenu(int id, Inventory inventory, BlockPos pos) {
        super(ModMenus.PASSWORD_WORKBENCH.get(), id);
        this.pos = pos;
        for (int i = 0; i < 9; i++) {
            addSlot(new Slot(input, i, 30 + (i % 3) * 18, 17 + (i / 3) * 18));
        }
        addSlot(new Slot(result, 0, 124, 35) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });
        ModMenus.addPlayerSlots(this::addSlot, inventory, 84);
    }

    public BlockPos pos() { return pos; }

    @Override public boolean stillValid(Player player) { return true; }
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
