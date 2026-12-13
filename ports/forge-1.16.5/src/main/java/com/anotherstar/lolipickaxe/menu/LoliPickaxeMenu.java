package com.anotherstar.lolipickaxe.menu;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.StackCounts;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import com.anotherstar.lolipickaxe.storage.LoliFluidContainer;
import com.anotherstar.lolipickaxe.storage.LoliFluidStorage;
import com.anotherstar.lolipickaxe.storage.LoliStorageContainer;
import com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage;
import com.anotherstar.lolipickaxe.storage.StorageSpecial;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.Fluids;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.container.ClickType;
import net.minecraft.inventory.container.Container;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.util.IntReferenceHolder;
import net.minecraft.util.registry.Registry;
import net.minecraftforge.fluids.FluidStack;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 萝莉储物室的服务端容器。
 *
 * <p>数据仍由 {@link PagedPickaxeStorage} 读写（Pages/PageList/Items/CurPage 格式不变），
 * 但内存里换成「一格 = 一个物品原型 + 一个 BigInteger 数量」的模型：</p>
 * <ul>
 *   <li>原版 {@code ItemStack.Count} 是 byte/int，装不下真实数量；这里对界面永远只暴露数量 1，
 *       真实数量由 {@link #virtualCount(int)} 单独同步、由界面单独绘制。</li>
 *   <li>取出/放入/Shift 移动全部自己结算数量，不依赖原版 {@code Slot} 的「整格交换」逻辑，
 *       因此不会出现「显示 127 却把整格 1e100 换走」的丢物品路径。</li>
 *   <li>同一物品（物品 + NBT 全等）在读取时合并成一格，数量相加。</li>
 * </ul>
 *
 * <p>构造函数对空栈 / 空 NBT / 损坏 NBT 完全安全：任何读取失败都只清空当前页并记一条 ERROR，
 * 绝不向调用方抛异常（异常一旦冒到 {@code ServerPlayerEntity#tick}，容器会被直接关掉）。</p>
 */
public class LoliPickaxeMenu extends Container {

    public static final int STORAGE_SLOTS = PagedPickaxeStorage.SLOTS_PER_PAGE;
    public static final int FLUID_SLOTS = LoliFluidContainer.SLOTS;

    /** 特殊条目（液体 / 能量）在 NBT 里的固定占位，和自动收纳共用。 */
    private static final String TAG_SPECIAL_LAYOUT = "LoliSpecialLayout";
    private static final int TAG_COMPOUND = 10;

    private static final BigInteger MAX_COUNT = PagedPickaxeStorage.MAX_COUNT;

    private final ItemStack pickaxe;
    private final PlayerEntity viewer;
    private final PageStorage pageStorage = new PageStorage();
    private final LoliFluidContainer fluids = new LoliFluidContainer();

    /** 当前页特殊条目；客户端由同步包覆盖，服务端由 buildSpecials 生成。 */
    private final List<StorageSpecial> specials = new ArrayList<>();
    private final Map<Integer, StorageSpecial> specialsBySerial = new HashMap<>();

    private int page;
    /** 第一次 detectAndSendChanges 时强制把页码推给客户端。 */
    private boolean firstPageSync = true;
    /** 客户端收到的真实数量（下标 = 储物格）。 */
    private BigInteger[] syncedCounts;
    /** 搜索词只做展示过滤，不参与 NBT 写入。 */
    private String search = "";

    // 服务端增量同步用的上一份快照
    private String[] sentCounts;
    private String sentFluidKey;
    private Map<Integer, StorageSpecial> sentSpecials;

    private boolean loadErrorLogged;
    private boolean saveErrorLogged;
    private boolean syncErrorLogged;

    public LoliPickaxeMenu(int windowId, PlayerInventory inventory) {
        this(windowId, inventory, findPickaxe(inventory == null ? null : inventory.player));
    }

    public LoliPickaxeMenu(int windowId, PlayerInventory inventory, ItemStack pickaxe) {
        super(ModMenus.LOLI_PICKAXE.get(), windowId);
        com.anotherstar.lolipickaxe.LoliPickaxe.LOGGER.info("[储物室] 菜单构造 id={} 客户端={}",
                windowId, inventory.player != null && inventory.player.world.isRemote);
        this.viewer = inventory.player;
        this.pickaxe = pickaxe == null ? ItemStack.EMPTY : pickaxe;
        this.page = PagedPickaxeStorage.curPage(this.pickaxe);
        this.fluids.bind(this.pickaxe);
        reloadPage();

        for (int index = 0; index < STORAGE_SLOTS; index++) {
            final int slot = index;
            addSlot(new Slot(pageStorage, slot, 8 + (slot % 9) * 18, 8 + (slot / 9) * 18) {
                @Override
                public boolean isItemValid(ItemStack stack) {
                    return mayStore(stack) && (pageStorage.amount(slot).signum() <= 0
                            || PageStorage.sameItem(pageStorage.item(slot), stack));
                }

                @Override
                public int getSlotStackLimit() {
                    return 64;
                }
            });
        }
        ModMenus.addPlayerSlots(this::addSlot, inventory, 174);

        // 页码走原版 trackInt：服务端改页后客户端自动收到，并重新载入自己的那份 NBT。
        trackInt(new IntReferenceHolder() {
            @Override
            public int get() {
                return page;
            }

            @Override
            public void set(int value) {
                int next = PagedPickaxeStorage.clampPage(value);
                if (next == page) return;
                page = next;
                reloadPage();
                syncedCounts = null;
            }

            /** 原版只在值变化时下发；第一 tick 强制同步一次，客户端 NBT 过期时也能对齐页码。 */
            @Override
            public boolean isDirty() {
                if (firstPageSync) {
                    firstPageSync = false;
                    return true;
                }
                return super.isDirty();
            }
        });

        if (!viewer.world.isRemote) {
            try {
                refreshSpecials();
            } catch (Throwable error) {
                logError("储物室特殊格初始化失败", error);
            }
        }
    }

    // ------------------------------------------------------------------
    // 对外状态
    // ------------------------------------------------------------------

    public ItemStack pickaxe() {
        return pickaxe;
    }

    public int page() {
        return page;
    }

    public LoliFluidContainer fluids() {
        return fluids;
    }

    public String search() {
        return search;
    }

    public boolean isFiltered() {
        return !search.isEmpty();
    }

    /** 搜索只影响界面显示；这里仅记录，不做任何容器重排或 NBT 写入。 */
    public void setSearch(String text) {
        String next = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        if (next.length() > 64) next = next.substring(0, 64);
        this.search = next;
    }

    /** 页码上限：普通萝莉由下界之星等级决定，氪金/阶乘集合按 MAX_PAGE。 */
    public int maxPage() {
        if (pickaxe.isEmpty()) return 0;
        int pages = PagedPickaxeStorage.pageCount(pickaxe);
        if (pages <= 0) return 0;
        return Math.min(pages - 1, PagedPickaxeStorage.MAX_PAGE);
    }

    /** 给界面显示的「当前页/总页数」；总页数过大时显示 ∞。 */
    public String pageSummary() {
        int total = pickaxe.isEmpty() ? 1 : Math.max(1, PagedPickaxeStorage.pageCount(pickaxe));
        String totalText = total > 9999 ? "∞" : String.valueOf(total);
        return (page + 1) + "/" + totalText;
    }

    // ------------------------------------------------------------------
    // 页面读写
    // ------------------------------------------------------------------

    /** 读取当前页，并按「物品 + NBT」把重复条目合并成一格（数量相加）。 */
    private void reloadPage() {
        pageStorage.clearAll();
        if (pickaxe.isEmpty()) return;
        try {
            LoliStorageContainer raw = new LoliStorageContainer();
            PagedPickaxeStorage.loadVirtual(pickaxe, page, raw);
            for (int slot = 0; slot < STORAGE_SLOTS; slot++) {
                ItemStack prototype = raw.prototype(slot);
                BigInteger count = raw.count(slot);
                if (prototype.isEmpty() || count.signum() <= 0) continue;

                int mergeTarget = -1;
                for (int other = 0; other < STORAGE_SLOTS; other++) {
                    if (other == slot) continue;
                    if (pageStorage.amount(other).signum() <= 0) continue;
                    if (!PageStorage.sameItem(pageStorage.item(other), prototype)) continue;
                    mergeTarget = other;
                    break;
                }
                if (mergeTarget < 0) {
                    pageStorage.set(slot, prototype, count);
                    continue;
                }
                BigInteger have = pageStorage.amount(mergeTarget);
                BigInteger sum = have.add(count);
                if (sum.compareTo(MAX_COUNT) <= 0) {
                    pageStorage.set(mergeTarget, pageStorage.item(mergeTarget), sum);
                } else {
                    // 理论上限（1e1000）已经满了：多出来的部分留在本格，绝不丢弃。
                    pageStorage.set(mergeTarget, pageStorage.item(mergeTarget), MAX_COUNT);
                    pageStorage.set(slot, prototype, sum.subtract(MAX_COUNT));
                }
            }
        } catch (Throwable error) {
            pageStorage.clearAll();
            if (!loadErrorLogged) {
                loadErrorLogged = true;
                logError("读取储物室页面失败（已按空页打开）", error);
            }
        }
    }

    /** 把当前页写回萝莉 NBT；只在服务端执行。 */
    public void savePage() {
        if (pickaxe.isEmpty() || viewer.world.isRemote) return;
        if (page < 0 || page > PagedPickaxeStorage.MAX_PAGE) return;
        try {
            LoliStorageContainer out = new LoliStorageContainer();
            for (int slot = 0; slot < STORAGE_SLOTS; slot++) {
                if (pageStorage.amount(slot).signum() <= 0) continue;
                out.setRaw(slot, pageStorage.item(slot), pageStorage.amount(slot));
            }
            PagedPickaxeStorage.saveVirtual(pickaxe, page, out);
        } catch (Throwable error) {
            if (!saveErrorLogged) {
                saveErrorLogged = true;
                logError("保存储物室页面失败", error);
            }
        }
    }

    /** 服务端切页：载入新页并立刻全量同步（只靠每 10 tick 的增量会让界面停在上一个页）。 */
    public void setPage(int target) {
        int next = PagedPickaxeStorage.clampPage(target);
        if (next == page) return;
        page = next;
        reloadPage();
        syncedCounts = null;
        sentCounts = null;
        sentFluidKey = null;
        sentSpecials = null;
        specials.clear();
        specialsBySerial.clear();
        if (viewer.world.isRemote) return;
        try {
            fluids.reload();
            detectAndSendChanges();
            pushCounts();
            refreshSpecials();
            pushFluids();
            pushSpecials();
        } catch (Throwable error) {
            logSyncError(error);
        }
    }

    // ------------------------------------------------------------------
    // 数量同步
    // ------------------------------------------------------------------

    /**
     * 该格真实数量。客户端同步包会把它镜像进 {@link PageStorage}，
     * 所以本地点击预测和界面显示用的是同一份值；服务端则始终是内存里的权威值。
     */
    public BigInteger virtualCount(int slot) {
        return pageStorage.amount(slot);
    }

    /** 客户端收到全量数量。 */
    public void setVirtualCounts(String[] counts) {
        BigInteger[] parsed = new BigInteger[STORAGE_SLOTS];
        for (int slot = 0; slot < STORAGE_SLOTS; slot++) {
            parsed[slot] = BigInteger.ZERO;
            if (counts == null || slot >= counts.length || counts[slot] == null) continue;
            try {
                BigInteger value = new BigInteger(counts[slot]);
                if (value.signum() > 0) parsed[slot] = value.min(MAX_COUNT);
            } catch (NumberFormatException ignored) {
                parsed[slot] = BigInteger.ZERO;
            }
        }
        this.syncedCounts = parsed;
        for (int slot = 0; slot < STORAGE_SLOTS; slot++) pageStorage.setAmount(slot, parsed[slot]);
    }

    /** 客户端收到增量数量；全量包还没到就先忽略。 */
    public void applyCountDelta(int[] slots, String[] counts) {
        if (slots == null || counts == null || syncedCounts == null) return;
        for (int i = 0; i < slots.length && i < counts.length; i++) {
            int slot = slots[i];
            if (slot < 0 || slot >= STORAGE_SLOTS) continue;
            try {
                BigInteger value = new BigInteger(counts[i]);
                BigInteger safe = value.signum() < 0 ? BigInteger.ZERO : value.min(MAX_COUNT);
                syncedCounts[slot] = safe;
                pageStorage.setAmount(slot, safe);
            } catch (NumberFormatException ignored) {
                syncedCounts[slot] = BigInteger.ZERO;
                pageStorage.setAmount(slot, BigInteger.ZERO);
            }
        }
    }

    public void setFluidCounts(String[] ids, String[] amounts) {
        fluids.setFrom(ids, amounts);
    }

    public void refreshFluids() {
        fluids.reload();
    }

    /** 服务端把当前页的槽位、数量、液体、特殊条目全量下发。 */
    public void syncStorage() {
        if (viewer.world.isRemote) return;
        try {
            fluids.reload();
            detectAndSendChanges();
            pushCounts();
            refreshSpecials();
            pushFluids();
            pushSpecials();
        } catch (Throwable error) {
            logSyncError(error);
        }
    }

    private String[] countStrings() {
        String[] out = new String[STORAGE_SLOTS];
        for (int slot = 0; slot < STORAGE_SLOTS; slot++) out[slot] = pageStorage.amount(slot).toString();
        return out;
    }

    private void pushCounts() {
        ServerPlayerEntity player = serverPlayer();
        if (player == null) return;
        String[] counts = countStrings();
        sentCounts = counts;
        ModNetwork.sendStorageCounts(player, windowId, page, counts);
    }

    private void pushCountsIfChanged() {
        if (sentCounts == null) {
            pushCounts();
            return;
        }
        pushCountDelta();
    }

    /** 只发发生变化的格子，避免每次点击都把 81 个 BigInteger 字符串全量发一遍。 */
    private void pushCountDelta() {
        String[] counts = countStrings();
        if (sentCounts == null) {
            pushCounts();
            return;
        }
        int changed = 0;
        int[] slots = new int[STORAGE_SLOTS];
        String[] values = new String[STORAGE_SLOTS];
        for (int slot = 0; slot < STORAGE_SLOTS; slot++) {
            if (counts[slot].equals(sentCounts[slot])) continue;
            slots[changed] = slot;
            values[changed] = counts[slot];
            changed++;
        }
        sentCounts = counts;
        if (changed == 0) return;
        ServerPlayerEntity player = serverPlayer();
        if (player == null) return;
        int[] outSlots = new int[changed];
        String[] outValues = new String[changed];
        System.arraycopy(slots, 0, outSlots, 0, changed);
        System.arraycopy(values, 0, outValues, 0, changed);
        ModNetwork.sendStorageDelta(player, windowId, outSlots, outValues);
    }

    private void pushFluids() {
        ServerPlayerEntity player = serverPlayer();
        if (player == null) return;
        String[] ids = fluids.ids();
        String[] amounts = fluids.amounts();
        sentFluidKey = fluidKey(ids, amounts);
        ModNetwork.sendFluidCounts(player, windowId, ids, amounts);
    }

    private void pushFluidsIfChanged() {
        String[] ids = fluids.ids();
        String[] amounts = fluids.amounts();
        String key = fluidKey(ids, amounts);
        if (key.equals(sentFluidKey)) return;
        sentFluidKey = key;
        ServerPlayerEntity player = serverPlayer();
        if (player == null) return;
        ModNetwork.sendFluidCounts(player, windowId, ids, amounts);
    }

    private static String fluidKey(String[] ids, String[] amounts) {
        StringBuilder builder = new StringBuilder();
        for (String id : ids) builder.append(id).append(':');
        builder.append('#');
        for (String amount : amounts) builder.append(amount).append(':');
        return builder.toString();
    }

    private void pushSpecials() {
        ServerPlayerEntity player = serverPlayer();
        if (player == null) return;
        StorageSpecial[] built = buildSpecials();
        Map<Integer, StorageSpecial> current = new HashMap<>();
        for (StorageSpecial entry : built) current.put(entry.serial(), entry);
        sentSpecials = current;
        specials.clear();
        specialsBySerial.clear();
        for (StorageSpecial entry : built) {
            specials.add(entry);
            specialsBySerial.put(entry.serial(), entry);
        }
        ModNetwork.sendSpecials(player, windowId, built);
    }

    private void pushSpecialsIfChanged() {
        StorageSpecial[] built = buildSpecials();
        Map<Integer, StorageSpecial> current = new HashMap<>();
        for (StorageSpecial entry : built) current.put(entry.serial(), entry);
        if (current.equals(sentSpecials)) return;
        List<StorageSpecial> changed = new ArrayList<>();
        for (Map.Entry<Integer, StorageSpecial> entry : current.entrySet()) {
            if (!entry.getValue().equals(sentSpecials == null ? null : sentSpecials.get(entry.getKey()))) {
                changed.add(entry.getValue());
            }
        }
        List<Integer> removed = new ArrayList<>();
        if (sentSpecials != null) {
            for (Integer serial : sentSpecials.keySet()) {
                if (!current.containsKey(serial)) removed.add(serial);
            }
        }
        sentSpecials = current;
        specials.clear();
        specialsBySerial.clear();
        for (StorageSpecial entry : built) {
            specials.add(entry);
            specialsBySerial.put(entry.serial(), entry);
        }
        ServerPlayerEntity player = serverPlayer();
        if (player == null) return;
        int[] removedIds = new int[removed.size()];
        for (int i = 0; i < removed.size(); i++) removedIds[i] = removed.get(i);
        ModNetwork.sendSpecialDelta(player, windowId, removedIds, changed.toArray(new StorageSpecial[0]));
    }

    private ServerPlayerEntity serverPlayer() {
        if (viewer.world.isRemote || pickaxe.isEmpty()) return null;
        return viewer instanceof ServerPlayerEntity ? (ServerPlayerEntity) viewer : null;
    }

    // ------------------------------------------------------------------
    // 特殊条目（液体 / 能量）
    // ------------------------------------------------------------------

    public List<StorageSpecial> specials() {
        return specials;
    }

    /** 该格显示的特殊条目；格子里已经有物品时按普通物品格处理。 */
    public StorageSpecial specialAt(int slot) {
        if (slot < 0 || slot >= STORAGE_SLOTS) return null;
        if (pageStorage.amount(slot).signum() > 0) return null;
        for (StorageSpecial entry : specials) {
            if (entry.slot() == slot && entry.page() == page) return entry;
        }
        return null;
    }

    /** 该格是否被特殊条目保留（即使当前被物品占用也不允许再放入）。 */
    public boolean isSpecialSlot(int slot) {
        if (slot < 0 || slot >= STORAGE_SLOTS) return false;
        for (StorageSpecial entry : specials) {
            if (entry.slot() == slot && entry.page() == page) return true;
        }
        return false;
    }

    /** 客户端收到全量特殊条目。 */
    public void setSpecials(StorageSpecial[] entries) {
        specialsBySerial.clear();
        if (entries != null) {
            for (StorageSpecial entry : entries) {
                if (entry != null && entry.isValid()) specialsBySerial.put(entry.serial(), entry);
            }
        }
        rebuildSpecials();
    }

    /** 客户端应用特殊条目增量。 */
    public void applySpecialDelta(int[] removed, StorageSpecial[] changed) {
        if (removed != null) {
            for (int serial : removed) specialsBySerial.remove(serial);
        }
        if (changed != null) {
            for (StorageSpecial entry : changed) {
                if (entry != null && entry.isValid()) specialsBySerial.put(entry.serial(), entry);
            }
        }
        rebuildSpecials();
    }

    private void rebuildSpecials() {
        specials.clear();
        specials.addAll(specialsBySerial.values());
    }

    /** 服务端重算当前页特殊条目（顺带清理已经消失的液体占位）。 */
    public StorageSpecial[] buildSpecials() {
        if (pickaxe.isEmpty()) return new StorageSpecial[0];
        ListNBT layout = layoutList();

        List<String[]> fluidsAlive = new ArrayList<>();
        for (int i = 0; i < fluids.size(); i++) {
            Fluid fluid = fluids.fluid(i);
            if (fluid == Fluids.EMPTY) continue;
            fluidsAlive.add(new String[] {
                    Registry.FLUID.getKey(fluid).toString(),
                    new FluidStack(fluid, 1).getDisplayName().getString(),
                    fluids.amount(i).toString()});
        }

        Set<String> aliveKeys = new HashSet<>();
        for (String[] entry : fluidsAlive) aliveKeys.add(StorageSpecial.FLUID + ":" + entry[0]);
        aliveKeys.add(StorageSpecial.ENERGY + ":energy");
        for (int i = layout.size() - 1; i >= 0; i--) {
            CompoundNBT entry = layout.getCompound(i);
            if (!aliveKeys.contains(entry.getInt("Kind") + ":" + entry.getString("Id"))) layout.remove(i);
        }

        List<StorageSpecial> out = new ArrayList<>();
        for (int i = 0; i < fluidsAlive.size(); i++) {
            String[] fluid = fluidsAlive.get(i);
            CompoundNBT entry = assignLayout(layout, StorageSpecial.FLUID, fluid[0]);
            if (entry != null && entry.getInt("Page") == page) {
                out.add(new StorageSpecial(StorageSpecial.FLUID, entry.getInt("Slot"), page, i,
                        fluid[0], fluid[1], fluid[2]));
            }
        }
        CompoundNBT energy = assignLayout(layout, StorageSpecial.ENERGY, "energy");
        if (energy != null && energy.getInt("Page") == page) {
            out.add(new StorageSpecial(StorageSpecial.ENERGY, energy.getInt("Slot"), page, -1,
                    "", "能量", "∞ FE"));
        }
        writeLayout(layout);
        return out.toArray(new StorageSpecial[0]);
    }

    private ListNBT layoutList() {
        if (pickaxe.isEmpty()) return new ListNBT();
        return pickaxe.getOrCreateTag().getList(TAG_SPECIAL_LAYOUT, TAG_COMPOUND);
    }

    private void writeLayout(ListNBT layout) {
        if (pickaxe.isEmpty()) return;
        pickaxe.getOrCreateTag().put(TAG_SPECIAL_LAYOUT, layout);
    }

    private CompoundNBT assignLayout(ListNBT layout, int kind, String id) {
        for (int i = 0; i < layout.size(); i++) {
            CompoundNBT entry = layout.getCompound(i);
            if (entry.getInt("Kind") == kind && id.equals(entry.getString("Id"))) return entry;
        }
        int slot = freeSlotForLayout(layout);
        if (slot < 0) return null;
        CompoundNBT entry = new CompoundNBT();
        entry.putInt("Kind", kind);
        entry.putString("Id", id);
        entry.putInt("Page", page);
        entry.putInt("Slot", slot);
        layout.add(entry);
        return entry;
    }

    private int freeSlotForLayout(ListNBT layout) {
        for (int slot = 0; slot < STORAGE_SLOTS; slot++) {
            if (pageStorage.amount(slot).signum() > 0) continue;
            boolean used = false;
            for (int i = 0; i < layout.size(); i++) {
                CompoundNBT entry = layout.getCompound(i);
                if (entry.getInt("Page") == page && entry.getInt("Slot") == slot) {
                    used = true;
                    break;
                }
            }
            if (!used) return slot;
        }
        return -1;
    }

    private void refreshSpecials() {
        StorageSpecial[] built = buildSpecials();
        specials.clear();
        specialsBySerial.clear();
        for (StorageSpecial entry : built) {
            if (!entry.isValid()) continue;
            specials.add(entry);
            specialsBySerial.put(entry.serial(), entry);
        }
    }

    /** 服务端把某种液体置顶（界面上点一下液体格）。 */
    public void prioritizeSpecial(int kind, String id) {
        if (pickaxe.isEmpty() || id == null) return;
        if (kind != StorageSpecial.FLUID) return;
        boolean exists = false;
        for (StorageSpecial entry : specials) {
            if (entry.kind() == kind && id.equals(entry.id())) {
                exists = true;
                break;
            }
        }
        if (!exists) return;
        Fluid fluid = LoliFluidStorage.byKey(id);
        if (fluid == Fluids.EMPTY) return;
        LoliFluidStorage.prioritize(pickaxe, fluid);
        fluids.reload();
        detectAndSendChanges();
        pushCounts();
        pushFluids();
        refreshSpecials();
        pushSpecials();
    }

    /** 服务端把特殊条目移动到指定页/格。 */
    public void moveSpecial(int kind, String id, int targetPage, int targetSlot) {
        if (pickaxe.isEmpty() || id == null) return;
        if (kind < StorageSpecial.FLUID || kind > StorageSpecial.ENERGY) return;
        if (targetSlot < 0 || targetSlot >= STORAGE_SLOTS) return;
        int destination = PagedPickaxeStorage.clampPage(targetPage);
        if (!PagedPickaxeStorage.unlimitedPages(pickaxe) && destination > maxPage()) return;
        if (destination == page && pageStorage.amount(targetSlot).signum() > 0) return;

        ListNBT layout = layoutList();
        CompoundNBT moving = null;
        CompoundNBT occupied = null;
        for (int i = 0; i < layout.size(); i++) {
            CompoundNBT entry = layout.getCompound(i);
            if (entry.getInt("Kind") == kind && id.equals(entry.getString("Id"))) moving = entry;
            if (entry.getInt("Page") == destination && entry.getInt("Slot") == targetSlot) occupied = entry;
        }
        if (moving == null || occupied != null) return;
        moving.putInt("Page", destination);
        moving.putInt("Slot", targetSlot);
        writeLayout(layout);
        detectAndSendChanges();
        refreshSpecials();
        pushSpecials();
    }

    /** 服务端结算特殊格点击：空光标点液体 = 置顶；拿桶/装桶按容器能力处理。 */
    public void handleSpecialClick(int slot, int button, PlayerEntity player) {
        if (player == null || pickaxe.isEmpty()) return;
        if (slot < 0 || slot >= STORAGE_SLOTS || button < 0 || button > 2) return;
        StorageSpecial special = specialAt(slot);
        if (special == null) return;

        if (special.kind() == StorageSpecial.FLUID) {
            ItemStack carried = player.inventory.getItemStack();
            if (carried.isEmpty()) {
                if (button == 0) prioritizeSpecial(special.kind(), special.id());
                return;
            }
            int fluidIndex = -1;
            for (int i = 0; i < fluids.size(); i++) {
                if (special.id().equals(Registry.FLUID.getKey(fluids.fluid(i)).toString())) {
                    fluidIndex = i;
                    break;
                }
            }
            if (fluidIndex < 0) return;
            LoliFluidContainer.BucketResult result;
            if (carried.getItem() == net.minecraft.item.Items.BUCKET) {
                result = fluids.fillBucketResult(fluidIndex, carried, player);
            } else {
                result = fluids.drainBucketResult(fluidIndex, carried, player);
            }
            if (!result.success()) return;
            player.inventory.setItemStack(result.carried());
            fluids.reload();
            detectAndSendChanges();
            pushCounts();
            pushFluids();
            refreshSpecials();
            pushSpecials();
            return;
        }

        if (button == 0 && player.inventory.getItemStack().isEmpty()) {
            prioritizeSpecial(special.kind(), special.id());
        }
    }

    // ------------------------------------------------------------------
    // 原版容器回调
    // ------------------------------------------------------------------

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (viewer.world.isRemote) return;
        ServerPlayerEntity player = serverPlayer();
        if (player == null) return;
        try {
            if (player.ticksExisted % 10 == 0) {
                fluids.reload();
                pushCountsIfChanged();
                pushFluidsIfChanged();
                pushSpecialsIfChanged();
            }
        } catch (Throwable error) {
            logSyncError(error);
        }
    }

    @Override
    public ItemStack slotClick(int slotId, int button, ClickType clickType, PlayerEntity player) {
        if (slotId >= 0 && slotId < STORAGE_SLOTS) {
            return clickPageSlot(slotId, button, clickType, player);
        }
        return super.slotClick(slotId, button, clickType, player);
    }

    private ItemStack clickPageSlot(int slot, int button, ClickType clickType, PlayerEntity player) {
        ItemStack carried = player.inventory.getItemStack();
        if (clickType == ClickType.PICKUP) {
            if (button == 0) return pickUp(slot, player, carried, Integer.MAX_VALUE);
            if (button == 1) return pickUp(slot, player, carried, 1);
            return carried;
        }
        if (clickType == ClickType.QUICK_MOVE) {
            takeIntoInventory(slot, player);
            afterChange();
            return carried;
        }
        if (clickType == ClickType.THROW) {
            throwFromPage(slot, button == 0 ? Integer.MAX_VALUE : 1, player);
            afterChange();
            return carried;
        }
        // SWAP / CLONE / QUICK_CRAFT / PICKUP_ALL：整格交换会销毁 BigInteger 数量，一律忽略。
        return carried;
    }

    /** 左/右键：光标空则取出（左键最多一组，右键 1 个），光标有物品则放入。 */
    private ItemStack pickUp(int slot, PlayerEntity player, ItemStack carried, int limit) {
        if (carried.isEmpty()) {
            ItemStack prototype = pageStorage.item(slot);
            BigInteger have = pageStorage.amount(slot);
            if (prototype.isEmpty() || have.signum() <= 0) return carried;
            int want = Math.min(limit, Math.max(1, prototype.getMaxStackSize()));
            ItemStack taken = pageStorage.take(slot, want);
            if (taken.isEmpty()) return carried;
            player.inventory.setItemStack(taken);
            afterChange();
            return taken;
        }
        if (!mayStore(carried)) return carried;
        int moved = pageStorage.put(slot, limit == 1 ? StackCounts.withCount(carried, 1) : carried);
        if (moved > 0) {
            ItemStack rest = carried.copy();
            rest.shrink(moved);
            player.inventory.setItemStack(rest.isEmpty() ? ItemStack.EMPTY : rest);
            afterChange();
        }
        return player.inventory.getItemStack();
    }

    /** Shift+点击储藏格：按背包实际容量搬到玩家背包，搬多少扣多少。 */
    private void takeIntoInventory(int slot, PlayerEntity player) {
        ItemStack prototype = pageStorage.item(slot);
        BigInteger have = pageStorage.amount(slot);
        if (prototype.isEmpty() || have.signum() <= 0) return;
        int maxStack = Math.max(1, prototype.getMaxStackSize());
        PlayerInventory inventory = player.inventory;
        BigInteger remaining = have;
        for (int i = 0; i < 36 && remaining.signum() > 0; i++) {
            ItemStack target = inventory.getStackInSlot(i);
            int space;
            if (target.isEmpty()) {
                space = maxStack;
            } else if (PageStorage.sameItem(target, prototype)) {
                space = Math.max(1, target.getMaxStackSize()) - target.getCount();
            } else {
                continue;
            }
            if (space <= 0) continue;
            int take = remaining.min(BigInteger.valueOf(space)).intValue();
            if (take <= 0) continue;
            if (target.isEmpty()) {
                inventory.setInventorySlotContents(i, StackCounts.withCount(prototype, take));
            } else {
                target.grow(take);
            }
            remaining = remaining.subtract(BigInteger.valueOf(take));
        }
        int moved = have.subtract(remaining).min(BigInteger.valueOf(Integer.MAX_VALUE)).intValue();
        if (moved <= 0) return;
        pageStorage.take(slot, moved);
        inventory.markDirty();
    }

    /** Q / Ctrl+Q：从储藏格丢出物品。 */
    private void throwFromPage(int slot, int limit, PlayerEntity player) {
        ItemStack prototype = pageStorage.item(slot);
        BigInteger have = pageStorage.amount(slot);
        if (prototype.isEmpty() || have.signum() <= 0) return;
        int want = Math.min(limit, Math.max(1, prototype.getMaxStackSize()));
        ItemStack dropped = pageStorage.take(slot, want);
        if (dropped.isEmpty()) return;
        player.dropItem(dropped, false);
    }

    /** 把所有可放入的同类/空格都塞进当前页，返回实际放入数量。 */
    private int depositIntoPage(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0;
        int remaining = stack.getCount();
        for (int slot = 0; slot < STORAGE_SLOTS && remaining > 0; slot++) {
            if (pageStorage.amount(slot).signum() <= 0) continue;
            if (isSpecialSlot(slot)) continue;
            if (!PageStorage.sameItem(pageStorage.item(slot), stack)) continue;
            remaining -= pageStorage.put(slot, StackCounts.withCount(stack, remaining));
        }
        for (int slot = 0; slot < STORAGE_SLOTS && remaining > 0; slot++) {
            if (pageStorage.amount(slot).signum() > 0) continue;
            if (isSpecialSlot(slot)) continue;
            remaining -= pageStorage.put(slot, StackCounts.withCount(stack, remaining));
        }
        return stack.getCount() - remaining;
    }

    @Override
    public ItemStack transferStackInSlot(PlayerEntity player, int index) {
        if (index < 0 || index >= this.inventorySlots.size()) return ItemStack.EMPTY;
        Slot slot = this.inventorySlots.get(index);
        if (slot == null || !slot.getHasStack()) return ItemStack.EMPTY;

        if (index < STORAGE_SLOTS) {
            ItemStack prototype = pageStorage.item(index);
            BigInteger before = pageStorage.amount(index);
            if (prototype.isEmpty() || before.signum() <= 0) return ItemStack.EMPTY;
            takeIntoInventory(index, player);
            BigInteger after = pageStorage.amount(index);
            int moved = before.subtract(after).min(BigInteger.valueOf(Integer.MAX_VALUE)).intValue();
            if (moved <= 0) return ItemStack.EMPTY;
            slot.onSlotChanged();
            afterChange();
            return StackCounts.withCount(prototype, moved);
        }

        ItemStack stack = slot.getStack();
        if (!mayStore(stack)) return ItemStack.EMPTY;
        int moved = depositIntoPage(stack);
        if (moved <= 0) return ItemStack.EMPTY;
        stack.shrink(moved);
        slot.onSlotChanged();
        if (stack.isEmpty()) slot.putStack(ItemStack.EMPTY);
        afterChange();
        return StackCounts.withCount(stack, moved);
    }

    private void afterChange() {
        if (viewer.world.isRemote) return;
        detectAndSendChanges();
        if (sentCounts == null) {
            pushCounts();
        } else {
            pushCountDelta();
        }
        refreshSpecials();
        pushSpecials();
    }

    @Override
    public void onContainerClosed(PlayerEntity player) {
        super.onContainerClosed(player);
        if (!player.world.isRemote) savePage();
    }

    @Override
    public boolean canInteractWith(PlayerEntity player) {
        return true;
    }

    // ------------------------------------------------------------------
    // 规则与工具
    // ------------------------------------------------------------------

    /** 能否放进储物室：自己的萝莉镐、四级防遗失萝莉、别人绑定的萝莉都不收。 */
    private boolean mayStore(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return true;
        if (!pickaxe.isEmpty() && PageStorage.sameItem(stack, pickaxe)) return false;
        if (Factorial.level(stack) >= 6) return false;
        return !Factorial.belongsToOther(stack, viewer);
    }

    private static ItemStack findPickaxe(PlayerEntity player) {
        if (player == null) return ItemStack.EMPTY;
        ItemStack main = player.getHeldItemMainhand();
        if (main.getItem() instanceof SmallLoliPickaxeItem) return main;
        ItemStack off = player.getHeldItemOffhand();
        if (off.getItem() instanceof SmallLoliPickaxeItem) return off;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = player.inventory.getStackInSlot(i);
            if (stack.getItem() instanceof SmallLoliPickaxeItem) return stack;
        }
        return ItemStack.EMPTY;
    }

    private void logSyncError(Throwable error) {
        if (syncErrorLogged) return;
        syncErrorLogged = true;
        logError("储物室同步失败（后续不再重复记录）", error);
    }

    private static void logError(String message, Throwable error) {
        LoliPickaxe.LOGGER.error("[LoliPickaxe] " + message, error);
    }

    /**
     * 一页 81 格的内存模型：物品原型（数量恒为 1）+ BigInteger 真实数量。
     *
     * <p>对原版暴露的 {@link ItemStack} 数量恒为 1，原版渲染/同步只负责「画哪个物品」，
     * 真实数量由界面按 {@link #virtualCount(int)} 单独绘制。</p>
     */
    private static final class PageStorage implements IInventory {

        private final ItemStack[] items = new ItemStack[STORAGE_SLOTS];
        private final BigInteger[] amounts = new BigInteger[STORAGE_SLOTS];

        PageStorage() {
            clearAll();
        }

        void clearAll() {
            for (int slot = 0; slot < STORAGE_SLOTS; slot++) {
                items[slot] = ItemStack.EMPTY;
                amounts[slot] = BigInteger.ZERO;
            }
        }

        ItemStack item(int slot) {
            return slot >= 0 && slot < STORAGE_SLOTS ? items[slot] : ItemStack.EMPTY;
        }

        BigInteger amount(int slot) {
            return slot >= 0 && slot < STORAGE_SLOTS ? amounts[slot] : BigInteger.ZERO;
        }

        void set(int slot, ItemStack prototype, BigInteger amount) {
            if (slot < 0 || slot >= STORAGE_SLOTS) return;
            if (prototype == null || prototype.isEmpty() || amount == null || amount.signum() <= 0) {
                items[slot] = ItemStack.EMPTY;
                amounts[slot] = BigInteger.ZERO;
                return;
            }
            items[slot] = single(prototype);
            amounts[slot] = amount.min(MAX_COUNT);
        }

        /** 只改数量，不动物品原型（客户端同步真实数量时用）。 */
        void setAmount(int slot, BigInteger amount) {
            if (slot < 0 || slot >= STORAGE_SLOTS) return;
            if (amount == null || amount.signum() <= 0) {
                items[slot] = ItemStack.EMPTY;
                amounts[slot] = BigInteger.ZERO;
                return;
            }
            amounts[slot] = amount.min(MAX_COUNT);
        }

        static ItemStack single(ItemStack stack) {
            ItemStack copy = stack.copy();
            copy.setCount(1);
            return copy;
        }

        /** 取出最多 amount 个，返回实际取出的那一叠（数量可能小于 amount）。 */
        ItemStack take(int slot, int amount) {
            if (amount <= 0) return ItemStack.EMPTY;
            BigInteger have = amount(slot);
            if (have.signum() <= 0) return ItemStack.EMPTY;
            ItemStack prototype = item(slot);
            if (prototype.isEmpty()) return ItemStack.EMPTY;
            int taken = have.min(BigInteger.valueOf(amount)).intValue();
            if (taken <= 0) return ItemStack.EMPTY;
            BigInteger left = have.subtract(BigInteger.valueOf(taken));
            if (left.signum() <= 0) {
                set(slot, ItemStack.EMPTY, BigInteger.ZERO);
            } else {
                amounts[slot] = left;
            }
            ItemStack out = prototype.copy();
            out.setCount(taken);
            return out;
        }

        /** 放入最多 stack.getCount() 个，返回实际放入数量。 */
        int put(int slot, ItemStack stack) {
            if (stack == null || stack.isEmpty()) return 0;
            BigInteger have = amount(slot);
            if (have.signum() > 0 && !sameItem(item(slot), stack)) return 0;
            BigInteger space = MAX_COUNT.subtract(have);
            if (space.signum() <= 0) return 0;
            int moved = space.min(BigInteger.valueOf(stack.getCount())).intValue();
            if (moved <= 0) return 0;
            if (have.signum() <= 0) items[slot] = single(stack);
            amounts[slot] = have.add(BigInteger.valueOf(moved));
            return moved;
        }

        static boolean sameItem(ItemStack a, ItemStack b) {
            return a != null && b != null && !a.isEmpty() && !b.isEmpty()
                    && ItemStack.areItemsEqual(a, b)
                    && ItemStack.areItemStackTagsEqual(a, b);
        }

        @Override
        public int getSizeInventory() {
            return STORAGE_SLOTS;
        }

        @Override
        public boolean isEmpty() {
            for (BigInteger amount : amounts) {
                if (amount.signum() > 0) return false;
            }
            return true;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            BigInteger amount = amount(slot);
            if (amount.signum() <= 0) return ItemStack.EMPTY;
            ItemStack prototype = item(slot);
            if (prototype.isEmpty()) return ItemStack.EMPTY;
            ItemStack out = prototype.copy();
            out.setCount(1);
            return out;
        }

        @Override
        public ItemStack decrStackSize(int slot, int amount) {
            return take(slot, amount);
        }

        @Override
        public ItemStack removeStackFromSlot(int slot) {
            return take(slot, LoliStorageContainer.DISPLAY_LIMIT);
        }

        @Override
        public void setInventorySlotContents(int slot, ItemStack stack) {
            if (stack == null || stack.isEmpty()) {
                set(slot, ItemStack.EMPTY, BigInteger.ZERO);
                return;
            }
            // 原版同步只会带「数量 1」的显示栈：同种物品时保留真实数量，避免把 1e100 冲成 1。
            if (amount(slot).signum() > 0 && sameItem(item(slot), stack)) return;
            set(slot, stack, BigInteger.valueOf(Math.max(1, stack.getCount())));
        }

        @Override
        public void markDirty() {
        }

        @Override
        public boolean isUsableByPlayer(PlayerEntity player) {
            return true;
        }

        @Override
        public void clear() {
            clearAll();
        }
    }
}
