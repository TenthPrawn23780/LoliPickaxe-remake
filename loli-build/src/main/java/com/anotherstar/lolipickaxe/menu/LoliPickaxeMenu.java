package com.anotherstar.lolipickaxe.menu;

import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import com.anotherstar.lolipickaxe.storage.LoliFluidContainer;
import com.anotherstar.lolipickaxe.storage.LoliFluidStorage;
import com.anotherstar.lolipickaxe.storage.LoliGasStorage;
import com.anotherstar.lolipickaxe.storage.LoliHeatStorage;
import com.anotherstar.lolipickaxe.storage.StorageSpecial;
import com.anotherstar.lolipickaxe.storage.LoliStorageContainer;
import com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.math.BigInteger;
import com.anotherstar.lolipickaxe.core.Factorial;

/** 萝莉背包：每页 81 格，页数由 LoliBackpackPage 决定。 */
public class LoliPickaxeMenu extends AbstractContainerMenu {

    public static final int STORAGE_SLOTS = PagedPickaxeStorage.SLOTS_PER_PAGE;

    public static final int FLUID_SLOTS = LoliFluidContainer.SLOTS;

    private final LoliStorageContainer container;
    private final LoliFluidContainer fluids = new LoliFluidContainer();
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
        this.fluids.bind(pickaxe);

        for (int i = 0; i < STORAGE_SLOTS; i++) {
            addSlot(new Slot(container, i, 8 + (i % 9) * 18, 8 + (i / 9) * 18) {
                /** 不允许放入自己；四级（终极）防遗失，任何普通仓库都不接收。 */
                @Override public boolean mayPlace(ItemStack stack) {
                    if (isFiltered()) return false;
                    if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return true;
                    if (ItemStack.isSameItemSameTags(stack, pickaxe)) return false;
                    // 别人绑定的萝莉不能放进自己的储物室。
                    if (com.anotherstar.lolipickaxe.core.Factorial.belongsToOther(stack, player)) return false;
                    return com.anotherstar.lolipickaxe.core.Factorial.level(stack) < 6;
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

    public LoliFluidContainer fluids() { return fluids; }

    /** 该格显示的特殊条目（液体/气体/热量/能量），没有则 null。 */
    public StorageSpecial specialAt(int slot) {
        for (StorageSpecial special : specials) {
            if (special.slot() == slot) return special;
        }
        return null;
    }

    public void setSpecials(StorageSpecial[] entries) {
        this.specials = new java.util.ArrayList<>(java.util.List.of(entries));
        this.lastSpecialSignature = signature(entries);
    }

    public java.util.List<StorageSpecial> specials() { return specials; }

    /** 服务端生成条目并分配到空格；液体优先，其次气体、热量、能量。 */
    public StorageSpecial[] buildSpecials() {
        java.util.List<StorageSpecial> out = new java.util.ArrayList<>();
        boolean[] used = new boolean[STORAGE_SLOTS];
        int f = 0;
        for (int i = 0; i < STORAGE_SLOTS && f < fluids.size(); i++) {
            if (!container.prototype(i).isEmpty() || used[i]) continue;
            var fluid = fluids.fluid(f);
            if (fluid == net.minecraft.world.level.material.Fluids.EMPTY) continue;
            String name = new net.minecraftforge.fluids.FluidStack(fluid, 1).getDisplayName().getString();
            out.add(new StorageSpecial(StorageSpecial.FLUID, i, f,
                    net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(fluid).toString(),
                    name, fluids.amount(f).toString()));
            used[i] = true;
            f++;
        }
        for (var gas : LoliGasStorage.list(pickaxe)) {
            int slot = firstEmpty(used);
            if (slot < 0) break;
            out.add(new StorageSpecial(StorageSpecial.GAS, slot, -1,
                    gas.getTypeRegistryName().toString(), gas.getTextComponent().getString(),
                    String.valueOf(gas.getAmount())));
            used[slot] = true;
        }
        var heat = LoliHeatStorage.amount(pickaxe);
        if (heat.signum() > 0) {
            int slot = firstEmpty(used);
            if (slot >= 0) {
                out.add(new StorageSpecial(StorageSpecial.HEAT, slot, -1, "", "热量", heat.toString()));
                used[slot] = true;
            }
        }
        int slot = firstEmpty(used);
        if (slot >= 0) {
            out.add(new StorageSpecial(StorageSpecial.ENERGY, slot, -1, "", "能量", "∞ FE"));
        }
        return out.toArray(new StorageSpecial[0]);
    }

    private int firstEmpty(boolean[] used) {
        for (int i = 0; i < STORAGE_SLOTS; i++) {
            if (!used[i] && container.prototype(i).isEmpty()) return i;
        }
        return -1;
    }

    private static String signature(StorageSpecial[] entries) {
        StringBuilder sb = new StringBuilder();
        for (StorageSpecial e : entries) {
            sb.append(e.kind()).append(':').append(e.slot()).append(':').append(e.id())
              .append(':').append(e.amount()).append('|');
        }
        return sb.toString();
    }

    public void refreshFluids() { fluids.reload(); }

    /** 客户端收到液体格数据。 */
    public void setFluidCounts(String[] ids, String[] amounts) {
        fluids.setFrom(ids, amounts);
    }

    public void setRenderCountOne(boolean value) { this.renderCountOne = value; }

    /** 把当前页内容写回物品 NBT。 */
    public void savePage() {
        if (isFiltered()) return;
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
    private String lastFluidSignature;
    private String lastSpecialSignature;
    private java.util.List<StorageSpecial> specials = new java.util.ArrayList<>();

    /** 当前搜索词；非空时容器只保留匹配项并压缩排列，且禁止改动。 */
    private String search = "";

    public boolean isFiltered() { return !search.isEmpty(); }

    public String search() { return search; }

    /** 服务端设置搜索：先把当前页写回，再按名称过滤并压缩显示。 */
    public void setSearch(String text) {
        String next = text == null ? "" : text.trim().toLowerCase(java.util.Locale.ROOT);
        if (next.equals(search)) return;
        if (search.isEmpty() && !next.isEmpty()) savePage();
        search = next;
        container.clearContent();
        if (search.isEmpty()) {
            PagedPickaxeStorage.loadVirtual(pickaxe, page, container);
        } else {
            LoliStorageContainer source = new LoliStorageContainer();
            PagedPickaxeStorage.loadVirtual(pickaxe, page, source);
            int target = 0;
            for (int i = 0; i < STORAGE_SLOTS && target < STORAGE_SLOTS; i++) {
                ItemStack proto = source.prototype(i);
                if (proto.isEmpty()) continue;
                if (!proto.getHoverName().getString().toLowerCase(java.util.Locale.ROOT).contains(search)) continue;
                container.setRaw(target++, proto, source.count(i));
            }
        }
        syncedCounts = null;
        lastSentCounts = null;
        broadcastChanges();
    }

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
    public void clicked(int slotId, int button, net.minecraft.world.inventory.ClickType clickType, Player player) {
        StorageSpecial special = specialAt(slotId);
        if (special != null && special.kind() == StorageSpecial.FLUID) {
            int index = special.fluidIndex();
            ItemStack carried = getCarried();
            boolean changed = false;
            if (carried.getItem() == net.minecraft.world.item.Items.BUCKET) {
                // 光标必须拿着空桶才取液；不给免费桶。
                changed = fluids.fillBucket(index, carried, player);
                if (changed && carried.isEmpty()) setCarried(ItemStack.EMPTY);
            } else if (carried.getItem() instanceof net.minecraft.world.item.BucketItem) {
                changed = fluids.drainBucket(index, carried, player);
                if (changed && carried.isEmpty()) setCarried(ItemStack.EMPTY);
            }
            if (changed) {
                broadcastChanges();
                if (player instanceof ServerPlayer sp) {
                    ModNetwork.sendStorageCounts(sp, containerId, page, container.countStrings());
                }
            }
            return;
        }
        super.clicked(slotId, button, clickType, player);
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
            String[] ids = fluids.ids();
            String[] amounts = fluids.amounts();
            String signature = String.join("|", ids) + "#" + String.join("|", amounts);
            if (!signature.equals(lastFluidSignature)) {
                lastFluidSignature = signature;
                ModNetwork.sendFluidCounts(serverPlayer, containerId, ids, amounts);
            }
            StorageSpecial[] built = buildSpecials();
            String specialSignature = signature(built);
            if (!specialSignature.equals(lastSpecialSignature)) {
                lastSpecialSignature = specialSignature;
                ModNetwork.sendSpecials(serverPlayer, containerId, built);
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
        if (!player.level().isClientSide() && !pickaxe.isEmpty() && !isFiltered()) {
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
            } else if (ItemStack.isSameItemSameTags(target, one)) {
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
            boolean same = stack == pickaxe || ItemStack.isSameItemSameTags(stack, pickaxe);
            if (same) return ItemStack.EMPTY;
            if (com.anotherstar.lolipickaxe.core.Factorial.level(stack) >= 6) return ItemStack.EMPTY;
        }

        ItemStack prototype = stack.copy();
        prototype.setCount(1);
        BigInteger remaining = BigInteger.valueOf(stack.getCount());
        for (int i = 0; i < STORAGE_SLOTS && remaining.signum() > 0; i++) {
            BigInteger have = container.count(i);
            ItemStack existing = container.prototype(i);
            if (have.signum() > 0 && !ItemStack.isSameItemSameTags(existing, prototype)) continue;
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
}
