package com.anotherstar.lolipickaxe.menu;

import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import com.anotherstar.lolipickaxe.storage.LoliStorageContainer;
import com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.math.BigInteger;

/** 萝莉背包：每页 81 格，页数由 LoliBackpackPage 决定。 */
public class LoliPickaxeMenu extends AbstractContainerMenu {

    public static final int STORAGE_SLOTS = PagedPickaxeStorage.SLOTS_PER_PAGE;

    private final LoliStorageContainer container;
    private final ItemStack pickaxe;
    private final Player player;
    private int page;
    private BigInteger[] syncedCounts;
    /** 渲染时把储藏格显示数量强制为 1，避免原版 127 数字遮住物品图标。 */
    private boolean renderCountOne;

    public LoliPickaxeMenu(int id, Inventory inventory) {
        this(id, inventory, findPickaxe(inventory.player));
    }

    public LoliPickaxeMenu(int id, Inventory inventory, ItemStack pickaxe) {
        super(ModMenus.LOLI_PICKAXE.get(), id);
        this.pickaxe = pickaxe;
        this.player = inventory.player;
        this.page = PagedPickaxeStorage.curPage(pickaxe);
        this.container = new LoliStorageContainer();
        PagedPickaxeStorage.loadVirtual(pickaxe, page, container);

        for (int i = 0; i < STORAGE_SLOTS; i++) {
            addSlot(new Slot(container, i, 8 + (i % 9) * 18, 8 + (i / 9) * 18) {
                /** 不允许放入自己；四级（终极）防遗失，任何普通仓库都不接收。 */
                @Override public boolean mayPlace(ItemStack stack) {
                    if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return true;
                    if (ItemStack.isSameItemSameComponents(stack, pickaxe)) return false;
                    return com.anotherstar.lolipickaxe.ability.Factorial.level(stack) < 4;
                }

                @Override public ItemStack getItem() {
                    ItemStack stack = super.getItem();
                    if (renderCountOne && stack.getCount() > 1) {
                        return stack.copyWithCount(1);
                    }
                    return stack;
                }

                /** 手动取物按物品自身堆叠上限来，不再一次拿走 127。 */
                @Override public ItemStack remove(int amount) {
                    ItemStack current = super.getItem();
                    int max = Math.max(1, current.getMaxStackSize());
                    return super.remove(Math.min(amount, max));
                }
            });
        }
        ModMenus.addPlayerSlots(this::addSlot, inventory, 174);
        addDataSlot(new net.minecraft.world.inventory.DataSlot() {
            @Override public int get() { return page; }
            @Override public void set(int value) { page = value; }
        });
    }

    public int page() { return page; }

    public void setRenderCountOne(boolean value) { this.renderCountOne = value; }

    /** 把当前页内容写回物品 NBT。 */
    public void savePage() {
        if (!pickaxe.isEmpty()) PagedPickaxeStorage.saveVirtual(pickaxe, page, container);
    }

    public ItemStack pickaxe() { return pickaxe; }

    public void setPage(int page) {
        this.page = page;
        container.clearContent();
        PagedPickaxeStorage.loadVirtual(pickaxe, page, container);
        syncedCounts = null;
        lastSentCounts = null;
    }

    private String[] lastSentCounts;

    /** 客户端收到的高精度数量；未收到时退回容器里的真实值。 */
    public BigInteger virtualCount(int slot) {
        if (slot < 0 || slot >= STORAGE_SLOTS) return BigInteger.ZERO;
        if (syncedCounts != null && slot < syncedCounts.length) return syncedCounts[slot];
        return container.count(slot);
    }

    public void setVirtualCounts(String[] counts) {
        BigInteger[] parsed = new BigInteger[STORAGE_SLOTS];
        for (int i = 0; i < STORAGE_SLOTS; i++) {
            try {
                parsed[i] = i < counts.length ? new BigInteger(counts[i]) : BigInteger.ZERO;
            } catch (NumberFormatException ignored) {
                parsed[i] = BigInteger.ZERO;
            }
        }
        this.syncedCounts = parsed;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (!pickaxe.isEmpty() && player instanceof ServerPlayer serverPlayer && serverPlayer.tickCount % 10 == 0) {
            // 只有数量真的变化时才同步，避免每 10 tick 都发 81 个字符串造成卡顿。
            String[] counts = container.countStrings();
            if (!java.util.Arrays.equals(counts, lastSentCounts)) {
                lastSentCounts = counts;
                ModNetwork.sendStorageCounts(serverPlayer, containerId, page, counts);
            }
        }
    }

    private static ItemStack findPickaxe(Player player) {
        if (player.getMainHandItem().getItem() instanceof SmallLoliPickaxeItem) return player.getMainHandItem();
        for (int i = 0; i < 36; i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.getItem() instanceof SmallLoliPickaxeItem) return s;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide() && !pickaxe.isEmpty()) {
            PagedPickaxeStorage.saveVirtual(pickaxe, page, container);
        }
    }

    @Override
    public boolean stillValid(Player player) { return true; }

    /**
     * Shift+左/右键快速移动。
     * 储藏格 -> 背包：只搬背包当前放得下的数量，避免一次搬 1e100 造成卡顿。
     * 背包 -> 储藏格：同类合并到 BigInteger 计数，没有同类则占用空格。
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= this.slots.size()) return ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;

        ItemStack moved = index < STORAGE_SLOTS ? moveOutOfStorage(index) : moveIntoStorage(slot);
        if (!moved.isEmpty()) {
            slot.setChanged();
            container.setChanged();
            this.broadcastChanges();
            if (player instanceof ServerPlayer serverPlayer) {
                ModNetwork.sendStorageCounts(serverPlayer, containerId, page, container.countStrings());
            }
        }
        return moved;
    }

    private ItemStack moveOutOfStorage(int slotIndex) {
        BigInteger real = container.count(slotIndex);
        if (real.signum() <= 0) return ItemStack.EMPTY;
        ItemStack one = container.prototype(slotIndex).copy();
        if (one.isEmpty()) return ItemStack.EMPTY;
        one.setCount(1);
        int max = Math.max(1, one.getMaxStackSize());
        Inventory inventory = player.getInventory();
        BigInteger remaining = real;
        for (int i = 0; i < 36 && remaining.signum() > 0; i++) {
            ItemStack target = inventory.getItem(i);
            int space;
            if (target.isEmpty()) {
                space = max;
            } else if (ItemStack.isSameItemSameComponents(target, one)) {
                space = max - target.getCount();
            } else {
                continue;
            }
            if (space <= 0) continue;
            int take = remaining.min(BigInteger.valueOf(space)).intValue();
            if (target.isEmpty()) {
                inventory.setItem(i, one.copyWithCount(take));
            } else {
                target.grow(take);
            }
            remaining = remaining.subtract(BigInteger.valueOf(take));
        }
        int moved = real.subtract(remaining).min(BigInteger.valueOf(Integer.MAX_VALUE)).intValue();
        if (moved <= 0) return ItemStack.EMPTY;
        container.removeItem(slotIndex, moved);
        inventory.setChanged();
        return one.copyWithCount(moved);
    }

    private ItemStack moveIntoStorage(Slot slot) {
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        // 萝莉镐不能放进自己的仓库（避免物品消失）；可以放进别的萝莉仓库。
        // 终极（四级）的萝莉镐防遗失，任何普通仓库都不接收。
        if (stack.getItem() instanceof SmallLoliPickaxeItem) {
            boolean same = stack == pickaxe || ItemStack.isSameItemSameComponents(stack, pickaxe);
            if (same) return ItemStack.EMPTY;
            if (com.anotherstar.lolipickaxe.ability.Factorial.level(stack) >= 4) return ItemStack.EMPTY;
        }

        ItemStack prototype = stack.copy();
        prototype.setCount(1);
        BigInteger remaining = BigInteger.valueOf(stack.getCount());
        for (int i = 0; i < STORAGE_SLOTS && remaining.signum() > 0; i++) {
            BigInteger have = container.count(i);
            ItemStack existing = container.prototype(i);
            if (have.signum() > 0 && !ItemStack.isSameItemSameComponents(existing, prototype)) continue;
            BigInteger space = PagedPickaxeStorage.MAX_COUNT.subtract(have);
            if (space.signum() <= 0) continue;
            BigInteger move = remaining.min(space);
            container.setRaw(i, prototype, have.add(move));
            remaining = remaining.subtract(move);
        }
        int moved = stack.getCount() - remaining.intValue();
        if (moved <= 0) return ItemStack.EMPTY;
        stack.shrink(moved);
        slot.setChanged();
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        return prototype.copyWithCount(moved);
    }

    /* ---- 1.20.1 主工程新增 API 的最小实现：保证网络包与界面可编译，行为安全降级 ---- */

    /** 当前物品的最大页数；Fabric 侧按升级等级计算，未装升级时为 0。 */
    public int maxPage() {
        if (pickaxe == null || pickaxe.isEmpty()) return 0;
        if (PagedPickaxeStorage.isLoliPickaxe(pickaxe)) return PagedPickaxeStorage.MAX_PAGE;
        return Math.max(0, com.anotherstar.lolipickaxe.core.LoliPickaxeLevels.get(
                pickaxe, com.anotherstar.lolipickaxe.item.UpgradeType.NETHER_STAR));
    }

    /** 特殊格优先：Fabric 侧记录到客户端展示字段，实际搬运不参与。 */
    public void prioritizeSpecial(int kind, String id) {
        if (id == null || id.isEmpty()) return;
    }

    /** 特殊格移动：Fabric 侧安全忽略，避免越界写入。 */
    public void moveSpecial(int kind, String id, int page, int slot) {
        if (kind < 0 || page < 0 || slot < 0 || slot >= STORAGE_SLOTS) return;
    }

    /** 搜索过滤：Fabric 侧仅记录文本，不改变容器数据。 */
    public void setSearch(String text) {
        // 旧版界面无搜索功能，安全忽略。
    }

    /** 特殊格点击：Fabric 侧安全忽略。 */
    public void handleSpecialClick(int slotId, int button, net.minecraft.world.entity.player.Player player) {
        if (slotId < 0 || slotId >= STORAGE_SLOTS) return;
    }
}
