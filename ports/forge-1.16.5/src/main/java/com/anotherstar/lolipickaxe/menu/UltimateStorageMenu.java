package com.anotherstar.lolipickaxe.menu;

import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.storage.UltimateStorage;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.container.Container;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;

/**
 * 终极专属储藏室：一页 81 格，只接受普通/氪金萝莉。
 *
 * <p>1.16.5 用 {@link Inventory} 代替 SimpleContainer；数据仍走
 * {@link UltimateStorage}（游戏目录下的独立 NBT 文件，跨存档保存）。</p>
 */
public class UltimateStorageMenu extends Container {

    public static final int STORAGE_SLOTS = UltimateStorage.SLOTS;

    private final IInventory container = new Inventory(STORAGE_SLOTS);
    private final PlayerEntity player;

    public UltimateStorageMenu(int id, PlayerInventory inventory) {
        super(ModMenus.ULTIMATE_STORAGE.get(), id);
        this.player = inventory.player;
        // 只有服务端读盘：客户端读的是玩家本机的同名文件，既浪费 IO 也会和服务器内容对不上。
        if (!inventory.player.level.isClientSide) {
            UltimateStorage.load(player.getUUID(), container);
        }

        for (int i = 0; i < STORAGE_SLOTS; i++) {
            final int slotIndex = i;
            addSlot(new Slot(container, i, 8 + (i % 9) * 18, 8 + (i / 9) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return false;
                    // 别人绑定的萝莉不能放进自己的专属储物室。
                    return !Factorial.belongsToOther(stack, UltimateStorageMenu.this.player);
                }

                @Override
                public int getMaxStackSize() { return 1; }
            });
        }
        ModMenus.addPlayerSlots(new java.util.function.Consumer<Slot>() {
            @Override
            public void accept(Slot slot) {
                addSlot(slot);
            }
        }, inventory, 174);
    }

    /**
     * 开启条件：曾拥有过四级阶乘普通萝莉/氪金萝莉即永久解锁，之后空手也能打开。
     */
    public static boolean qualifies(PlayerEntity player) {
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

    private static java.util.List<ItemStack> allStacks(PlayerEntity player) {
        java.util.List<ItemStack> list = new java.util.ArrayList<ItemStack>();
        list.add(player.getMainHandItem());
        list.add(player.getOffhandItem());
        for (int i = 0; i < player.inventory.getContainerSize(); i++) {
            list.add(player.inventory.getItem(i));
        }
        return list;
    }

    @Override
    public void removed(PlayerEntity player) {
        super.removed(player);
        if (!player.level.isClientSide) UltimateStorage.save(player.getUUID(), container);
    }

    /** 1.16.5 的标题由打开方传入；这里保留一个静态文案给界面层使用。 */
    public static ITextComponent title() {
        return new StringTextComponent("Ultimate Storage");
    }

    @Override
    public boolean stillValid(PlayerEntity player) { return true; }

    @Override
    public ItemStack quickMoveStack(PlayerEntity player, int index) {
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
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }
}
