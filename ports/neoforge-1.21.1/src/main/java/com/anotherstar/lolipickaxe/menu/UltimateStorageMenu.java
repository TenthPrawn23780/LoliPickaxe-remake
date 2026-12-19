package com.anotherstar.lolipickaxe.menu;

import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.storage.UltimateStorage;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 终极专属储藏室：一页 81 格，只接受普通/氪金萝莉。 */
public class UltimateStorageMenu extends AbstractContainerMenu {

    public static final int STORAGE_SLOTS = UltimateStorage.SLOTS;

    private final SimpleContainer container = new SimpleContainer(STORAGE_SLOTS);
    private final Player player;

    public UltimateStorageMenu(int id, Inventory inventory) {
        super(ModMenus.ULTIMATE_STORAGE.get(), id);
        this.player = inventory.player;
        // 只有服务端读盘：客户端读的是玩家本机的同名文件，既浪费 IO 也会和服务器内容对不上。
        if (!inventory.player.level().isClientSide()) {
            UltimateStorage.load(player.getUUID(), container);
        }

        for (int i = 0; i < STORAGE_SLOTS; i++) {
            addSlot(new Slot(container, i, 8 + (i % 9) * 18, 8 + (i / 9) * 18) {
                @Override public boolean mayPlace(ItemStack stack) {
                    if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return false;
                    // 别人绑定的萝莉不能放进自己的专属储物室。
                    return !Factorial.belongsToOther(stack, player);
                }
                @Override public int getMaxStackSize() { return 1; }
            });
        }
        ModMenus.addPlayerSlots(this::addSlot, inventory, 174);
    }

    /**
     * 开启条件：曾拥有过四级阶乘普通萝莉/氪金萝莉即永久解锁，之后空手也能打开。
     */
    public static boolean qualifies(Player player) {
        if (player == null) return false;
        // 一旦解锁就永久拥有，不因等级变化、丢失萝莉或制作者限制而回收。
        if (UltimateStorage.isUnlocked(player.getUUID())) return true;
        for (ItemStack stack : allStacks(player)) {
            if (Factorial.canUse(stack, player) && Factorial.level(stack) >= 6) {
                UltimateStorage.unlock(player.getUUID());
                return true;
            }
        }
        return false;
    }

    private static java.util.List<ItemStack> allStacks(Player player) {
        java.util.List<ItemStack> list = new java.util.ArrayList<>();
        list.add(player.getMainHandItem());
        list.add(player.getOffhandItem());
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            list.add(player.getInventory().getItem(i));
        }
        return list;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player.level().isClientSide()) return;
        if (!UltimateStorage.save(player.getUUID(), container)) {
            // 极端情况下存盘失败：把储物室物品退回背包/掉在脚下，绝不能因关界面直接消失。
            for (int i = 0; i < STORAGE_SLOTS; i++) {
                ItemStack stack = container.getItem(i);
                if (stack.isEmpty()) continue;
                container.setItem(i, ItemStack.EMPTY);
                if (!player.getInventory().add(stack)) player.drop(stack, false);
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
            net.minecraft.world.inventory.Slot slot = this.slots.get(i);
            if (!slot.getItem().isEmpty()) continue;
            // Slot#set 内部已经调用 container.setChanged()，这里只需要把变化推给客户端。
            slot.set(stack.copy());
            this.broadcastChanges();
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
     * 光标与格子都不动，既不会丢物品也不会产生幽灵物品。
     * （不能在客户端把物品塞回格子——客户端的容器是空副本，会和服务端错位。）</p>
     */
    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId == -999) {
            ItemStack carried = this.getCarried();
            if (!carried.isEmpty() && carried.getItem() instanceof SmallLoliPickaxeItem) return;
            super.clicked(slotId, button, clickType, player);
            return;
        }
        if (clickType == ClickType.THROW && slotId >= 0 && slotId < STORAGE_SLOTS) {
            ItemStack inSlot = this.slots.get(slotId).getItem();
            if (inSlot.getItem() instanceof SmallLoliPickaxeItem) return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public boolean stillValid(Player player) { return true; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= this.slots.size()) return ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();

        if (index < STORAGE_SLOTS) {
            // 储藏室 -> 玩家背包
            if (!this.moveItemStackTo(stack, STORAGE_SLOTS, this.slots.size(), true)) return ItemStack.EMPTY;
        } else {
            // 玩家背包 -> 储藏室（只接受萝莉镐；别人绑定的、以及不可放置的槽一律跳过）
            if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return ItemStack.EMPTY;
            if (Factorial.belongsToOther(stack, player)) return ItemStack.EMPTY;
            if (!this.moveItemStackTo(stack, 0, STORAGE_SLOTS, false)) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        return original;
    }
}
