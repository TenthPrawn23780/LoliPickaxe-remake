package com.anotherstar.lolipickaxe.menu;

import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.storage.UltimateStorage;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.container.Container;
import net.minecraft.inventory.container.ClickType;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.ItemStack;

/** 终极专属储藏室：一页 81 格，只接受普通/氪金萝莉。 */
public class UltimateStorageMenu extends Container {

    public static final int STORAGE_SLOTS = UltimateStorage.SLOTS;

    private final Inventory container = new Inventory(STORAGE_SLOTS);
    private final PlayerEntity player;

    public UltimateStorageMenu(int id, PlayerInventory inventory) {
        super(ModMenus.ULTIMATE_STORAGE.get(), id);
        this.player = inventory.player;
        // 只有服务端读盘：客户端读的是玩家本机的同名文件，既浪费 IO 也会和服务器内容对不上。
        if (!inventory.player.world.isRemote) {
            UltimateStorage.load(player.getUniqueID(), container);
        }

        for (int i = 0; i < STORAGE_SLOTS; i++) {
            addSlot(new Slot(container, i, 8 + (i % 9) * 18, 8 + (i / 9) * 18) {
                @Override public boolean isItemValid(ItemStack stack) {
                    if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return false;
                    // 别人绑定的萝莉不能放进自己的专属储物室。
                    return !Factorial.belongsToOther(stack, player);
                }
                @Override public int getSlotStackLimit() { return 1; }
            });
        }
        ModMenus.addPlayerSlots(this::addSlot, inventory, 174);
    }

    /**
     * 开启条件：曾拥有过四级阶乘普通萝莉/氪金萝莉即永久解锁，之后空手也能打开。
     */
    public static boolean qualifies(PlayerEntity player) {
        if (player == null) return false;
        // 一旦解锁就永久拥有，不因等级变化、丢失萝莉或制作者限制而回收。
        if (UltimateStorage.isUnlocked(player.getUniqueID())) return true;
        for (ItemStack stack : allStacks(player)) {
            if (Factorial.canUse(stack, player) && Factorial.level(stack) >= 6) {
                UltimateStorage.unlock(player.getUniqueID());
                return true;
            }
        }
        return false;
    }

    private static java.util.List<ItemStack> allStacks(PlayerEntity player) {
        java.util.List<ItemStack> list = new java.util.ArrayList<>();
        list.add(player.getHeldItemMainhand());
        list.add(player.getHeldItemOffhand());
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            list.add(player.inventory.getStackInSlot(i));
        }
        return list;
    }

    @Override
    public void onContainerClosed(PlayerEntity player) {
        super.onContainerClosed(player);
        if (player.world.isRemote) return;
        if (!UltimateStorage.save(player.getUniqueID(), container)) {
            // 极端情况下存盘失败：把储物室物品退回背包/掉在脚下，绝不能因关界面直接消失。
            for (int i = 0; i < STORAGE_SLOTS; i++) {
                ItemStack stack = container.getStackInSlot(i);
                if (stack.isEmpty()) continue;
                container.setInventorySlotContents(i, ItemStack.EMPTY);
                if (!player.inventory.addItemStackToInventory(stack)) player.dropItem(stack, false);
            }
        }
    }

    /**
     * 把一件物品放回本菜单自己的空格。
     *
     * <p>丢弃拦截必须走这里，不能调 {@code UltimateStorage.store}：本菜单构造时把文件读进
     * 自己的容器副本，关闭时又用这份副本覆盖整个文件，直接改文件会被旧副本抹掉，
     * 表现为「丢进去就永久消失」。</p>
     */
    public boolean storeBack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        for (int i = 0; i < STORAGE_SLOTS; i++) {
            Slot slot = this.inventorySlots.get(i);
            if (!slot.getStack().isEmpty()) continue;
            slot.putStack(stack.copy());
            slot.onSlotChanged();
            this.detectAndSendChanges();
            return true;
        }
        return false;
    }

    /**
     * 拦截储物室里的丢弃。
     *
     * <p>原版「丢到窗口外」走 {@code slotId == -999}：先把光标里的物品丢出去，
     * 再无条件把光标清空；「在格子上按 Q」走 {@link ClickType#THROW}。
     * 储物室里的物品一旦离开这个菜单的容器副本，关界面时就会被旧副本覆盖掉，
     * 所以这两条路径必须拦下。</p>
     *
     * <p><b>客户端和服务端都直接返回、不做任何修改</b>：两端行为完全一致，
     * 光标与格子都不动，既不会丢物品也不会产生幽灵物品。</p>
     */
    @Override
    public ItemStack slotClick(int slotId, int dragType, ClickType clickTypeIn, PlayerEntity player) {
        if (slotId == -999) {
            ItemStack carried = player.inventory.getItemStack();
            if (!carried.isEmpty() && carried.getItem() instanceof SmallLoliPickaxeItem) return ItemStack.EMPTY;
            return super.slotClick(slotId, dragType, clickTypeIn, player);
        }
        if (clickTypeIn == ClickType.THROW && slotId >= 0 && slotId < STORAGE_SLOTS) {
            ItemStack inSlot = this.inventorySlots.get(slotId).getStack();
            if (inSlot.getItem() instanceof SmallLoliPickaxeItem) return ItemStack.EMPTY;
        }
        return super.slotClick(slotId, dragType, clickTypeIn, player);
    }

    @Override
    public boolean canInteractWith(PlayerEntity player) { return true; }

    @Override
    public ItemStack transferStackInSlot(PlayerEntity player, int index) {
        if (index < 0 || index >= this.inventorySlots.size()) return ItemStack.EMPTY;
        Slot slot = this.inventorySlots.get(index);
        if (slot == null || !slot.getHasStack()) return ItemStack.EMPTY;
        ItemStack stack = slot.getStack();
        ItemStack original = stack.copy();

        if (index < STORAGE_SLOTS) {
            // 储藏室 -> 玩家背包
            if (!this.mergeItemStack(stack, STORAGE_SLOTS, this.inventorySlots.size(), true)) return ItemStack.EMPTY;
        } else {
            // 玩家背包 -> 储藏室（只接受萝莉镐；别人绑定的、以及不可放置的槽一律跳过）
            if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return ItemStack.EMPTY;
            if (Factorial.belongsToOther(stack, player)) return ItemStack.EMPTY;
            if (!this.mergeItemStack(stack, 0, STORAGE_SLOTS, false)) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.putStack(ItemStack.EMPTY); else slot.onSlotChanged();
        return original;
    }
}
