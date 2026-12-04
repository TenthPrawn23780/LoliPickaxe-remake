package com.anotherstar.lolipickaxe.menu;

import com.anotherstar.lolipickaxe.ability.Factorial;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.storage.UltimateStorage;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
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
        UltimateStorage.load(player.getUUID(), container);

        for (int i = 0; i < STORAGE_SLOTS; i++) {
            addSlot(new Slot(container, i, 8 + (i % 9) * 18, 8 + (i / 9) * 18) {
                @Override public boolean mayPlace(ItemStack stack) {
                    return stack.getItem() instanceof SmallLoliPickaxeItem;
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
        // 四级起的专属限制：持有别人的受保护萝莉时不能打开专属储物室。
        for (ItemStack stack : allStacks(player)) {
            if (Factorial.level(stack) >= 4 && !Factorial.canUse(stack, player)) return false;
        }
        if (UltimateStorage.isUnlocked(player.getUUID())) return true;
        for (ItemStack stack : allStacks(player)) {
            if (Factorial.level(stack) >= 6) {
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
        if (!player.level().isClientSide()) UltimateStorage.save(player.getUUID(), container);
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
            // 玩家背包 -> 储藏室（只接受萝莉镐，且不能是自己）
            if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return ItemStack.EMPTY;
            if (!this.moveItemStackTo(stack, 0, STORAGE_SLOTS, false)) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        return original;
    }
}
