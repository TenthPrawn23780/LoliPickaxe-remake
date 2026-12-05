package com.anotherstar.lolipickaxe.menu;

import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import com.anotherstar.lolipickaxe.storage.LoliFluidContainer;
import com.anotherstar.lolipickaxe.storage.LoliFluidStorage;
import com.anotherstar.lolipickaxe.storage.LoliGasStorage;
import com.anotherstar.lolipickaxe.storage.LoliHeatStorage;
import com.anotherstar.lolipickaxe.storage.StorageSpecial;
import com.anotherstar.lolipickaxe.storage.FluidSlotHandler;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.FluidActionResult;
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
            final int slotIndex = i;
            addSlot(new Slot(container, i, 8 + (i % 9) * 18, 8 + (i / 9) * 18) {
                /** 不允许放入自己；四级（终极）防遗失，任何普通仓库都不接收。 */
                @Override public boolean mayPlace(ItemStack stack) {
                    if (isSpecialSlot(slotIndex)) return false;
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
        if (!inventory.player.level().isClientSide()) {
            try {
                specials = new java.util.ArrayList<>(java.util.List.of(buildSpecials()));
            } catch (Throwable error) {
                specials = new java.util.ArrayList<>();
                com.anotherstar.lolipickaxe.LoliPickaxe.LOGGER.warn("[LoliPickaxe] 特殊储物初始化失败", error);
            }
        }
    }

    public int page() { return page; }

    public LoliFluidContainer fluids() { return fluids; }

    /** 该格显示的特殊条目（液体/气体/热量/能量），没有则 null。 */
    public StorageSpecial specialAt(int slot) {
        // 格子里已经有物品时按普通物品格处理，避免物品卡死拿不出来。
        if (slot < 0 || slot >= STORAGE_SLOTS || !container.prototype(slot).isEmpty()) return null;
        for (StorageSpecial special : specials) {
            if (special.slot() == slot) return special;
        }
        return null;
    }

    /** 是否是特殊条目保留格（即使当前被物品占用，也不允许再放入物品）。 */
    public boolean isSpecialSlot(int slot) {
        for (StorageSpecial special : specials) {
            if (special.slot() == slot) return true;
        }
        return false;
    }

    public void setSpecials(StorageSpecial[] entries) {
        specialBySerial.clear();
        for (StorageSpecial e : entries) specialBySerial.put(e.serial(), e);
        rebuildSpecials();
        this.lastSpecialSignature = signature(entries);
    }

    /** 客户端应用特殊条目增量。 */
    public void applySpecialDelta(int[] removed, StorageSpecial[] changed) {
        for (int serial : removed) specialBySerial.remove(serial);
        for (StorageSpecial e : changed) specialBySerial.put(e.serial(), e);
        rebuildSpecials();
    }

    private void rebuildSpecials() {
        this.specials = new java.util.ArrayList<>(specialBySerial.values());
    }

    public java.util.List<StorageSpecial> specials() { return specials; }

    /** 服务端把特殊条目置顶，链接方块输出时优先取它。 */
    public void prioritizeSpecial(int kind, String id) {
        if (kind == StorageSpecial.FLUID) {
            var fluid = com.anotherstar.lolipickaxe.storage.LoliFluidStorage.byKey(id);
            com.anotherstar.lolipickaxe.storage.LoliFluidStorage.prioritize(pickaxe, fluid);
            fluids.reload();
        } else if (kind == StorageSpecial.GAS) {
            com.anotherstar.lolipickaxe.storage.LoliGasStorage.prioritize(pickaxe, id);
        }
        broadcastChanges();
        if (player instanceof ServerPlayer sp) {
            ModNetwork.sendSpecials(sp, containerId, buildSpecials());
        }
    }

    /** 服务端把特殊条目移动到目标页/格，并写回 NBT。 */
    public void moveSpecial(int kind, String id, int page, int slot) {
        if (slot < 0 || slot >= STORAGE_SLOTS) return;
        net.minecraft.nbt.ListTag layout = layout();
        net.minecraft.nbt.CompoundTag target = null;
        net.minecraft.nbt.CompoundTag moving = null;
        for (int i = 0; i < layout.size(); i++) {
            net.minecraft.nbt.CompoundTag e = layout.getCompound(i);
            if (e.getInt("Kind") == kind && e.getString("Id").equals(id)) moving = e;
            if (e.getInt("Page") == page && e.getInt("Slot") == slot) target = e;
        }
        if (moving == null || target != null) return;
        moving.putInt("Page", page);
        moving.putInt("Slot", slot);
        pickaxe.getOrCreateTag().put("LoliSpecialLayout", layout);
        broadcastChanges();
        if (player instanceof ServerPlayer sp) {
            ModNetwork.sendSpecials(sp, containerId, buildSpecials());
        }
    }

    /** 服务端生成条目并分配到空格；液体优先，其次气体、热量、能量。 */
    /** 特殊条目在 NBT 中固定页/格；首次出现时分配，之后换页不再重复出现。 */
    public StorageSpecial[] buildSpecials() {
        net.minecraft.nbt.ListTag layout = layout();
        java.util.List<StorageSpecial> out = new java.util.ArrayList<>();
        int f = 0;
        for (int i = 0; i < fluids.size(); i++) {
            var fluid = fluids.fluid(i);
            if (fluid == net.minecraft.world.level.material.Fluids.EMPTY) continue;
            String id = net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(fluid).toString();
            String name = new net.minecraftforge.fluids.FluidStack(fluid, 1).getDisplayName().getString();
            net.minecraft.nbt.CompoundTag entry = assign(layout, StorageSpecial.FLUID, id);
            if (entry != null && entry.getInt("Page") == page) {
                out.add(new StorageSpecial(StorageSpecial.FLUID, entry.getInt("Slot"), page, f,
                        id, name, fluids.amount(i).toString()));
            }
            f++;
        }
        if (net.minecraftforge.fml.ModList.get().isLoaded("mekanism")) {
            for (var gas : LoliGasStorage.list(pickaxe)) {
            String id = gas.getTypeRegistryName().toString();
            net.minecraft.nbt.CompoundTag entry = assign(layout, StorageSpecial.GAS, id);
            if (entry != null && entry.getInt("Page") == page) {
                out.add(new StorageSpecial(StorageSpecial.GAS, entry.getInt("Slot"), page, -1,
                        id, gas.getTextComponent().getString(), String.valueOf(gas.getAmount())));
                }
            }
        }
        var heat = LoliHeatStorage.amount(pickaxe);
        if (heat.signum() > 0) {
            net.minecraft.nbt.CompoundTag entry = assign(layout, StorageSpecial.HEAT, "heat");
            if (entry != null && entry.getInt("Page") == page) {
                out.add(new StorageSpecial(StorageSpecial.HEAT, entry.getInt("Slot"), page, -1,
                        "", "热量", heat.toString()));
            }
        }
        net.minecraft.nbt.CompoundTag entry = assign(layout, StorageSpecial.ENERGY, "energy");
        if (entry != null && entry.getInt("Page") == page) {
            out.add(new StorageSpecial(StorageSpecial.ENERGY, entry.getInt("Slot"), page, -1,
                    "", "能量", "∞ FE"));
        }
        pickaxe.getOrCreateTag().put("LoliSpecialLayout", layout);
        return out.toArray(new StorageSpecial[0]);
    }

    private net.minecraft.nbt.ListTag layout() {
        net.minecraft.nbt.CompoundTag tag = pickaxe.getOrCreateTag();
        return tag.getList("LoliSpecialLayout", 10);
    }

    private net.minecraft.nbt.CompoundTag assign(net.minecraft.nbt.ListTag layout, int kind, String id) {
        for (int i = 0; i < layout.size(); i++) {
            net.minecraft.nbt.CompoundTag e = layout.getCompound(i);
            if (e.getInt("Kind") == kind && e.getString("Id").equals(id)) return e;
        }
        int slot = firstEmpty(layout);
        if (slot < 0) return null;
        net.minecraft.nbt.CompoundTag e = new net.minecraft.nbt.CompoundTag();
        e.putInt("Kind", kind);
        e.putString("Id", id);
        e.putInt("Page", page);
        e.putInt("Slot", slot);
        layout.add(e);
        return e;
    }

    private int firstEmpty(net.minecraft.nbt.ListTag layout) {
        for (int slot = 0; slot < STORAGE_SLOTS; slot++) {
            if (!container.prototype(slot).isEmpty()) continue;
            boolean used = false;
            for (int i = 0; i < layout.size(); i++) {
                net.minecraft.nbt.CompoundTag e = layout.getCompound(i);
                if (e.getInt("Page") == page && e.getInt("Slot") == slot) { used = true; break; }
            }
            if (!used) return slot;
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
    private final java.util.Map<Integer, StorageSpecial> specialBySerial = new java.util.HashMap<>();
    private java.util.Map<Integer, StorageSpecial> lastSpecialMap;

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

    /** 客户端应用增量数量。 */
    public void applyCountDelta(int[] slots, String[] counts) {
        for (int i = 0; i < slots.length && i < counts.length; i++) {
            int slot = slots[i];
            if (slot < 0 || slot >= STORAGE_SLOTS) continue;
            try {
                syncedCounts[slot] = new java.math.BigInteger(counts[i]);
            } catch (NumberFormatException ignored) {
                syncedCounts[slot] = java.math.BigInteger.ZERO;
            }
        }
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

    /** 服务端统一结算特殊格点击。 */
    public void handleSpecialClick(int slotId, int button, Player player) {
        StorageSpecial special = specialAt(slotId);
        if (special == null) return;
        ItemStack carried = getCarried();

        if (special.kind() == StorageSpecial.FLUID) {
            var fluid = com.anotherstar.lolipickaxe.storage.LoliFluidStorage.byKey(special.id());
            if (fluid == net.minecraft.world.level.material.Fluids.EMPTY) return;
            var handler = new FluidSlotHandler(pickaxe, fluid);

            // 和 Sophisticated 一样：只通过物品的 IFluidHandlerItem 能力交互，不猜桶。
            // 先判断能不能“完全装满/完全倒空”，避免只转移一部分。
            boolean emptyContainer = true;
            int needed = 0;
            var itemCap = carried.copyWithCount(1).getCapability(
                    net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER_ITEM).resolve();
            if (itemCap.isPresent()) {
                var itemHandler = itemCap.get();
                var content = itemHandler.getFluidInTank(0);
                if (!content.isEmpty()) {
                    emptyContainer = false;
                    needed = content.getAmount();
                } else {
                    needed = itemHandler.getTankCapacity(0);
                }
            }
            if (!emptyContainer && needed > handler.storedAmount()) return;
            if (emptyContainer && needed > handler.space()) return;

            FluidActionResult result = FluidUtil.tryEmptyContainer(
                    carried, handler, handler.getTankCapacity(0), player, true);
            if (!result.isSuccess()) {
                result = FluidUtil.tryFillContainer(
                        carried, handler, handler.getTankCapacity(0), player, true);
            }
            if (result.isSuccess()) {
                applyContainerResult(carried, result.getResult(), player);
                syncAll(player);
                return;
            }
        }

        if (button == 0 && carried.isEmpty()) {
            prioritizeSpecial(special.kind(), special.id());
        }
    }

    /** 容器数量 >1 时保留原堆叠，处理后的容器进背包或掉落；数量 =1 时直接替换光标。 */
    private void applyContainerResult(ItemStack original, ItemStack result, Player player) {
        if (result.isEmpty()) return;
        if (original.getCount() <= 1) {
            ItemStack single = result.copy();
            single.setCount(1);
            setCarried(single);
            return;
        }
        ItemStack remaining = original.copy();
        remaining.shrink(1);
        ItemStack produced = result.copy();
        produced.setCount(1);
        if (!player.getInventory().add(produced)) player.drop(produced, false);
        setCarried(remaining);
    }

    private void syncAll(Player player) {
        broadcastChanges();
        if (player instanceof ServerPlayer sp) {
            if (sp.connection != null) {
                sp.connection.send(new net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket(
                        containerId, 0, -1, getCarried()));
            }
            ModNetwork.sendStorageCounts(sp, containerId, page, container.countStrings());
            ModNetwork.sendSpecials(sp, containerId, buildSpecials());
        }
    }

    @Override
    public void clicked(int slotId, int button, net.minecraft.world.inventory.ClickType clickType, Player player) {
        StorageSpecial special = specialAt(slotId);
        if (special != null) {
            handleSpecialClick(slotId, button, player);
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
            if (lastSentCounts == null) {
                lastSentCounts = counts;
                ModNetwork.sendStorageCounts(serverPlayer, containerId, page, counts);
            } else if (!java.util.Arrays.equals(counts, lastSentCounts)) {
                int[] slots = new int[counts.length];
                String[] changed = new String[counts.length];
                int n = 0;
                for (int i = 0; i < counts.length; i++) {
                    if (!counts[i].equals(lastSentCounts[i])) {
                        slots[n] = i;
                        changed[n] = counts[i];
                        n++;
                    }
                }
                if (n > 0) {
                    int[] outSlots = java.util.Arrays.copyOf(slots, n);
                    String[] outCounts = java.util.Arrays.copyOf(changed, n);
                    ModNetwork.sendStorageDelta(serverPlayer, containerId, outSlots, outCounts);
                }
                lastSentCounts = counts;
            }
            String[] ids = fluids.ids();
            String[] amounts = fluids.amounts();
            String signature = String.join("|", ids) + "#" + String.join("|", amounts);
            if (!signature.equals(lastFluidSignature)) {
                lastFluidSignature = signature;
                ModNetwork.sendFluidCounts(serverPlayer, containerId, ids, amounts);
            }
            StorageSpecial[] built = buildSpecials();
            java.util.Map<Integer, StorageSpecial> current = new java.util.HashMap<>();
            for (StorageSpecial e : built) current.put(e.serial(), e);
            if (lastSpecialMap == null) {
                lastSpecialMap = current;
                specials = new java.util.ArrayList<>(current.values());
                ModNetwork.sendSpecials(serverPlayer, containerId, built);
            } else if (!current.equals(lastSpecialMap)) {
                java.util.List<StorageSpecial> changed = new java.util.ArrayList<>();
                for (var entry : current.entrySet()) {
                    if (!entry.getValue().equals(lastSpecialMap.get(entry.getKey()))) changed.add(entry.getValue());
                }
                int[] removed = lastSpecialMap.keySet().stream()
                        .filter(serial -> !current.containsKey(serial))
                        .mapToInt(Integer::intValue).toArray();
                if (!changed.isEmpty() || removed.length > 0) {
                    ModNetwork.sendSpecialDelta(serverPlayer, containerId, removed,
                            changed.toArray(new StorageSpecial[0]));
                }
                lastSpecialMap = current;
                specials = new java.util.ArrayList<>(current.values());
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
            if (isSpecialSlot(i)) continue;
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
