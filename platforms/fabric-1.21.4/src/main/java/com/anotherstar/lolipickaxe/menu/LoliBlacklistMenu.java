package com.anotherstar.lolipickaxe.menu;

import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * 黑名单：81 格，直接读写手持萝莉的 Blacklist NBT。
 * 点击强制 count=1 且光标物品不消耗；关闭 / 每次点击后立即回写，避免黑名单“消失”。
 */
public class LoliBlacklistMenu extends AbstractContainerMenu {

    public static final int SLOTS = 81;
    /** 每条记录同时保存注册名（供挖掘判定）与完整物品（供界面还原）。 */
    public static final String TAG_NAME = "Name";
    public static final String TAG_ITEM = "Item";

    private final SimpleContainer container = new SimpleContainer(SLOTS);
    private final ItemStack pickaxe;
    private final Player player;

    public LoliBlacklistMenu(int id, Inventory inventory) {
        super(ModMenus.LOLI_BLACKLIST.get(), id);
        this.player = inventory.player;
        this.pickaxe = findPickaxe(inventory.player);
        load();

        for (int i = 0; i < SLOTS; i++) {
            addSlot(new Slot(container, i, 8 + (i % 9) * 18, 8 + (i / 9) * 18) {
                @Override public int getMaxStackSize() { return 1; }
                @Override public boolean mayPlace(ItemStack stack) { return true; }
            });
        }
        ModMenus.addPlayerSlots(this::addSlot, inventory, 174);
    }

    private static ItemStack findPickaxe(Player player) {
        if (player.getMainHandItem().getItem() instanceof SmallLoliPickaxeItem) return player.getMainHandItem();
        if (player.getOffhandItem().getItem() instanceof SmallLoliPickaxeItem) return player.getOffhandItem();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.getItem() instanceof SmallLoliPickaxeItem) return s;
        }
        return ItemStack.EMPTY;
    }

    private void load() {
        container.clearContent();
        if (pickaxe.isEmpty()) return;
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(pickaxe);
        if (tag == null || !tag.contains(LoliPickaxeLevels.TAG_BLACKLIST)) return;
        ListTag list = tag.getList(LoliPickaxeLevels.TAG_BLACKLIST, 10);
        int count = Math.min(SLOTS, list.size());
        for (int i = 0; i < count; i++) {
            ItemStack stack = readEntry(list.getCompound(i));
            if (!stack.isEmpty()) container.setItem(i, stack.copyWithCount(1));
        }
    }

    private static ItemStack readEntry(CompoundTag entry) {
        if (entry.contains(TAG_ITEM, 10)) {
            ItemStack stack = ItemStack.parseOptional(com.anotherstar.lolipickaxe.api.Registries121.VANILLA, entry.getCompound(TAG_ITEM));
            if (!stack.isEmpty()) return stack;
        }
        String name = entry.getString(TAG_NAME);
        if (name.isEmpty()) return ItemStack.EMPTY;
        ResourceLocation rl = ResourceLocation.tryParse(name);
        if (rl == null) return ItemStack.EMPTY;
        var item = BuiltInRegistries.ITEM.getOptional(rl).orElse(net.minecraft.world.item.Items.AIR);
        return item == net.minecraft.world.item.Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    /** 把当前 81 格回写到萝莉物品的 Blacklist NBT（服务端）。 */
    private void save() {
        if (pickaxe.isEmpty() || player.level().isClientSide()) return;
        ListTag list = new ListTag();
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) continue;
            CompoundTag entry = new CompoundTag();
            entry.putString(TAG_NAME, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            entry.put(TAG_ITEM, stack.copyWithCount(1).save(com.anotherstar.lolipickaxe.api.Registries121.VANILLA, new CompoundTag()));
            list.add(entry);
        }
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(pickaxe);
        tag.put(LoliPickaxeLevels.TAG_BLACKLIST, list);
        com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(pickaxe, tag);
        player.getInventory().setChanged();
    }

    private boolean alreadyListed(ItemStack stack) {
        String name = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        for (int i = 0; i < SLOTS; i++) {
            ItemStack current = container.getItem(i);
            if (current.isEmpty()) continue;
            if (name.equals(BuiltInRegistries.ITEM.getKey(current.getItem()).toString())) return true;
        }
        return false;
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId >= 0 && slotId < SLOTS && clickType == ClickType.PICKUP) {
            ItemStack cursor = getCarried();
            if (!cursor.isEmpty()) {
                // 已存在同一物品时不重复添加，也不消耗光标。
                if (!alreadyListed(cursor)) {
                    ItemStack one = cursor.copy();
                    one.setCount(1);
                    container.setItem(slotId, one);
                    slots.get(slotId).setChanged();
                    save();
                    broadcastChanges();
                }
                // 光标物品始终不消耗
                setCarried(cursor);
                return;
            }
        }
        super.clicked(slotId, button, clickType, player);
        if (slotId >= 0 && slotId < SLOTS) {
            slots.get(slotId).setChanged();
            save();
            broadcastChanges();
        }
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        save();
    }

    @Override public boolean stillValid(Player player) { return true; }
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
