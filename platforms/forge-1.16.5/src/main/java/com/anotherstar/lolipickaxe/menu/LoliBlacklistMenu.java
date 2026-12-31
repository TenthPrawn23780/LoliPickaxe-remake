package com.anotherstar.lolipickaxe.menu;

import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import net.minecraft.item.Item;
import net.minecraft.util.registry.Registry;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.util.ResourceLocation;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.container.Container;
import net.minecraft.inventory.container.ClickType;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 黑名单：81 格，直接读写手持萝莉的 Blacklist NBT。
 * 点击强制 count=1 且光标物品不消耗；关闭 / 每次点击后立即回写，避免黑名单“消失”。
 */
public class LoliBlacklistMenu extends Container {

    public static final int SLOTS = 81;
    /** 每条记录同时保存注册名（供挖掘判定）与完整物品（供界面还原）。 */
    public static final String TAG_NAME = "Name";
    public static final String TAG_ITEM = "Item";

    private final Inventory container = new Inventory(SLOTS);
    private final ItemStack pickaxe;
    private final PlayerEntity player;

    public LoliBlacklistMenu(int id, PlayerInventory inventory) {
        super(ModMenus.LOLI_BLACKLIST.get(), id);
        this.player = inventory.player;
        this.pickaxe = findPickaxe(inventory.player);
        load();

        for (int i = 0; i < SLOTS; i++) {
            addSlot(new Slot(container, i, 8 + (i % 9) * 18, 8 + (i / 9) * 18) {
                @Override public int getSlotStackLimit() { return 1; }
                /** 只允许 clicked() 里的专用逻辑写入；原版交换/拖拽直接覆盖会吞掉光标物品。 */
                @Override public boolean isItemValid(ItemStack stack) { return false; }
            });
        }
        ModMenus.addPlayerSlots(this::addSlot, inventory, 174);
    }

    private static ItemStack findPickaxe(PlayerEntity player) {
        // 与加成检测一致：主手、副手、背包、光标；非制作者不计入。
        for (ItemStack stack : com.anotherstar.lolipickaxe.event.HeldLoliEvents.findUsablePickaxes(player)) {
            return stack;
        }
        return ItemStack.EMPTY;
    }

    private void load() {
        container.clear();
        if (pickaxe.isEmpty()) return;
        CompoundNBT tag = pickaxe.getTag();
        if (tag == null || !tag.contains(LoliPickaxeLevels.TAG_BLACKLIST)) return;
        ListNBT list = tag.getList(LoliPickaxeLevels.TAG_BLACKLIST, 10);
        int count = Math.min(SLOTS, list.size());
        for (int i = 0; i < count; i++) {
            ItemStack stack = readEntry(list.getCompound(i));
            if (!stack.isEmpty()) container.setInventorySlotContents(i, com.anotherstar.lolipickaxe.core.StackCounts.withCount(stack, 1));
        }
    }

    private static ItemStack readEntry(CompoundNBT entry) {
        if (entry.contains(TAG_ITEM, 10)) {
            ItemStack stack = ItemStack.read(entry.getCompound(TAG_ITEM));
            if (!stack.isEmpty()) return stack;
        }
        String name = entry.getString(TAG_NAME);
        if (name.isEmpty()) return ItemStack.EMPTY;
        ResourceLocation rl = com.anotherstar.lolipickaxe.LoliPickaxe.tryResourceLocation(name);
        if (rl == null) return ItemStack.EMPTY;
        Item item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(rl);
        return item == net.minecraft.item.Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    /** 把当前 81 格回写到萝莉物品的 Blacklist NBT（服务端）。 */
    private void save() {
        if (pickaxe.isEmpty() || player.world.isRemote) return;
        ListNBT list = new ListNBT();
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = container.getStackInSlot(i);
            if (stack.isEmpty()) continue;
            ResourceLocation id = Registry.ITEM.getKey(stack.getItem());
            if (id == null) continue;
            CompoundNBT entry = new CompoundNBT();
            entry.putString(TAG_NAME, id.toString());
            entry.put(TAG_ITEM, com.anotherstar.lolipickaxe.core.StackCounts.withCount(stack, 1).write(new CompoundNBT()));
            list.add(entry);
        }
        pickaxe.getOrCreateTag().put(LoliPickaxeLevels.TAG_BLACKLIST, list);
        player.inventory.markDirty();
    }

    private boolean alreadyListed(ItemStack stack) {
        String name = Registry.ITEM.getKey(stack.getItem()).toString();
        for (int i = 0; i < SLOTS; i++) {
            ItemStack current = container.getStackInSlot(i);
            if (current.isEmpty()) continue;
            if (name.equals(Registry.ITEM.getKey(current.getItem()).toString())) return true;
        }
        return false;
    }

    @Override
    public ItemStack slotClick(int slotId, int button, ClickType clickType, PlayerEntity player) {
        boolean ownSlot = slotId >= 0 && slotId < SLOTS;
        if (ownSlot && clickType == ClickType.PICKUP) {
            ItemStack cursor = player.inventory.getItemStack();
            if (!cursor.isEmpty()) {
                // 已存在同一物品时不重复添加，也不消耗光标。
                if (!alreadyListed(cursor)) {
                    ItemStack one = cursor.copy();
                    one.setCount(1);
                    container.setInventorySlotContents(slotId, one);
                    this.inventorySlots.get(slotId).onSlotChanged();
                    save();
                    detectAndSendChanges();
                }
                // 光标物品始终不消耗
                player.inventory.setItemStack(cursor);
                return ItemStack.EMPTY;
            }
        }
        // 黑名单格每格只记 1 个物品：交换、拖拽、复制这类点击方式会把整叠物品换进去而只存 1 个，
        // 直接忽略；只放行取出类操作（空手左键、Shift 移动、Q 丢弃）。
        if (ownSlot && clickType != ClickType.PICKUP
                && clickType != ClickType.QUICK_MOVE && clickType != ClickType.THROW) {
            return ItemStack.EMPTY;
        }
        ItemStack ret = super.slotClick(slotId, button, clickType, player);
        if (ownSlot) {
            this.inventorySlots.get(slotId).onSlotChanged();
            save();
            detectAndSendChanges();
        }
        return ret;
    }

    @Override
    public void onContainerClosed(PlayerEntity player) {
        super.onContainerClosed(player);
        save();
    }

    @Override public boolean canInteractWith(PlayerEntity player) { return true; }
    @Override public ItemStack transferStackInSlot(PlayerEntity player, int index) { return ItemStack.EMPTY; }
}
