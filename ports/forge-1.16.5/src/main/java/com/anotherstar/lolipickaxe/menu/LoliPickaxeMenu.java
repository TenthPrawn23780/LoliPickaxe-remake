package com.anotherstar.lolipickaxe.menu;

import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import com.anotherstar.lolipickaxe.storage.LoliFluidContainer;
import com.anotherstar.lolipickaxe.storage.LoliFluidStorage;
import com.anotherstar.lolipickaxe.storage.LoliGasStorage;
import com.anotherstar.lolipickaxe.storage.LoliHeatStorage;
import com.anotherstar.lolipickaxe.storage.LoliStorageContainer;
import com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage;
import com.anotherstar.lolipickaxe.storage.StorageSpecial;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.Fluids;
import net.minecraft.inventory.container.ClickType;
import net.minecraft.inventory.container.Container;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.registry.Registry;
import net.minecraftforge.fluids.FluidStack;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 萝莉背包：每页 81 格，页数由 LoliBackpackPage 决定。
 *
 * <p>1.16.5 的容器基类是 {@code Container}，打开由 {@link ModMenus} 注册的
 * {@code ContainerType} 完成；页数据与真实大数量仍走 {@link PagedPickaxeStorage}
 * 与 {@link LoliStorageContainer}，与 1.20.1 共用同一套 NBT 格式。</p>
 */
public class LoliPickaxeMenu extends Container {

    public static final int STORAGE_SLOTS = PagedPickaxeStorage.SLOTS_PER_PAGE;

    public static final int FLUID_SLOTS = LoliFluidContainer.SLOTS;

    /** 特殊条目在 NBT 中的固定页/格布局，避免每次打开界面都重新分配位置。 */
    public static final String TAG_LAYOUT = "LoliSpecialLayout";

    public int containerId;

    private final LoliStorageContainer container = new LoliStorageContainer();
    private final LoliFluidContainer fluids = new LoliFluidContainer();
    private final ItemStack pickaxe;
    private final PlayerEntity player;
    private int page;
    /** 当前搜索词；非空时容器只保留匹配项并压缩排列，且禁止改动。 */
    private String search = "";
    /** 客户端收到的高精度数量；未收到时退回容器里的真实值。 */
    private BigInteger[] syncedCounts;
    /** 客户端从同步包收到的特殊条目。 */
    private List<StorageSpecial> specials = new ArrayList<StorageSpecial>();
    /** 上一次全量同步的数量，用于只发增量。 */
    private String[] lastSentCounts;
    private String lastFluidSignature;
    private String lastSpecialSignature;

    public LoliPickaxeMenu(int id, PlayerInventory inventory) {
        this(id, inventory, HeldLoliEvents.findPickaxe(inventory.player));
    }

    public LoliPickaxeMenu(int id, PlayerInventory inventory, ItemStack pickaxe) {
        super(ModMenus.LOLI_PICKAXE.get(), id);
        this.containerId = id;
        this.pickaxe = pickaxe == null ? ItemStack.EMPTY : pickaxe;
        this.player = inventory.player;
        this.page = PagedPickaxeStorage.curPage(this.pickaxe);
        loadPage();
        this.fluids.bind(this.pickaxe);

        for (int i = 0; i < STORAGE_SLOTS; i++) {
            final int slotIndex = i;
            addSlot(new Slot(container, i, 8 + (i % 9) * 18, 8 + (i / 9) * 18) {
                /** 不允许放入自己；四级（终极）防遗失，任何普通仓库都不接收。 */
                @Override
                public boolean mayPlace(ItemStack stack) {
                    if (isSpecialSlot(slotIndex)) return false;
                    if (isFiltered()) return false;
                    // 非同种物品不能覆盖整格：原版交换只把「显示数量」（≤127）还给玩家，
                    // 直接覆盖会把整格 BigInteger 真实数量销毁，这里直接拒绝。
                    if (!LoliPickaxeMenu.this.container.mayReplace(slotIndex, stack)) return false;
                    if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return true;
                    if (ItemStack.isSameIgnoreDurability(stack, pickaxe)) return false;
                    // 别人绑定的萝莉不能放进自己的储物室。
                    if (Factorial.belongsToOther(stack, player)) return false;
                    return Factorial.level(stack) < 6;
                }

                /** 手动取物按物品自身堆叠上限来，不再一次拿走 127。 */
                @Override
                public ItemStack remove(int amount) {
                    ItemStack current = super.getItem();
                    int max = Math.max(1, current.getMaxStackSize());
                    return super.remove(Math.min(amount, max));
                }
            });
        }
        ModMenus.addPlayerSlots(new java.util.function.Consumer<Slot>() {
            @Override
            public void accept(Slot slot) {
                addSlot(slot);
            }
        }, inventory, 174);

        if (!inventory.player.level.isClientSide) {
            try {
                this.specials = new ArrayList<StorageSpecial>(Arrays.asList(buildSpecials()));
            } catch (RuntimeException error) {
                this.specials = new ArrayList<StorageSpecial>();
                com.anotherstar.lolipickaxe.LoliPickaxe.LOGGER.warn("[LoliPickaxe] 特殊储物初始化失败", error);
            }
        }
    }

    /* ---------------- 页与搜索 ---------------- */

    public int page() { return page; }

    public ItemStack pickaxe() { return pickaxe; }

    public LoliFluidContainer fluids() { return fluids; }

    /** 服务端认可的页码上限：普通萝莉按升级等级，氪金/阶乘集合按 MAX_PAGE。 */
    public int maxPage() {
        if (pickaxe.isEmpty()) return 0;
        int pages = PagedPickaxeStorage.pageCount(pickaxe);
        if (pages <= 0) return 0;
        return Math.min(pages - 1, PagedPickaxeStorage.MAX_PAGE);
    }

    /** 重置容器内容到当前页。 */
    private void loadPage() {
        container.clearContent();
        PagedPickaxeStorage.loadVirtual(pickaxe, page, container);
    }

    /** 把当前页内容写回物品 NBT。 */
    public void savePage() {
        if (isFiltered() || pickaxe.isEmpty()) return;
        if (page < 0 || page > PagedPickaxeStorage.MAX_PAGE) return;
        PagedPickaxeStorage.saveVirtual(pickaxe, page, container);
    }

    /**
     * 切页。页码先由服务端钳制（客户端传来的数字不可信），然后立刻重发全量同步包：
     * 只靠 broadcastChanges 里每 10 tick 的增量，客户端会停在上一个页面的内容上。
     */
    public void setPage(int page) {
        int target = PagedPickaxeStorage.clampPage(page);
        this.page = target;
        // 有搜索词时按新页重建过滤后的显示副本，否则会出现「界面还是过滤态、内容却是整页」的错位。
        applyFilter();
        syncedCounts = null;
        lastSentCounts = null;
        lastFluidSignature = null;
        lastSpecialSignature = null;
        specials = new ArrayList<StorageSpecial>();
        syncStorage();
    }

    public boolean isFiltered() { return !search.isEmpty(); }

    public String search() { return search; }

    /** 服务端设置搜索：先把当前页写回，再按名称过滤并压缩显示。 */
    public void setSearch(String text) {
        String next = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        // 搜索词只用于显示，长度与包上限一致，避免被超长字符串拖慢逐格名称比较。
        if (next.length() > 64) next = next.substring(0, 64);
        if (next.equals(search)) return;
        if (search.isEmpty() && !next.isEmpty()) savePage();
        search = next;
        applyFilter();
        syncedCounts = null;
        lastSentCounts = null;
        lastFluidSignature = null;
        lastSpecialSignature = null;
        syncStorage();
    }

    /**
     * 按当前搜索词重建「显示容器」（服务端）。
     * 搜索只影响显示：过滤时容器是压缩后的副本，所有写入路径都会被拦住，绝不回写 NBT。
     */
    private void applyFilter() {
        container.clearContent();
        if (search.isEmpty()) {
            PagedPickaxeStorage.loadVirtual(pickaxe, page, container);
            return;
        }
        LoliStorageContainer source = new LoliStorageContainer();
        PagedPickaxeStorage.loadVirtual(pickaxe, page, source);
        int target = 0;
        for (int i = 0; i < STORAGE_SLOTS && target < STORAGE_SLOTS; i++) {
            ItemStack proto = source.prototype(i);
            if (proto.isEmpty()) continue;
            if (!proto.getHoverName().getString().toLowerCase(Locale.ROOT).contains(search)) continue;
            container.setRaw(target++, proto, source.count(i));
        }
    }

    /* ---------------- 客户端同步 ---------------- */

    /** 客户端收到的高精度数量；未收到时退回容器里的真实值。 */
    public BigInteger virtualCount(int slot) {
        if (slot < 0 || slot >= STORAGE_SLOTS) return BigInteger.ZERO;
        if (syncedCounts != null && slot < syncedCounts.length) return syncedCounts[slot];
        return container.count(slot);
    }

    /** 客户端应用增量数量。 */
    public void applyCountDelta(int[] slots, String[] counts) {
        if (slots == null || counts == null) return;
        // 全量包还没到就先忽略增量，避免空指针；全量包一定先于增量包发出。
        if (syncedCounts == null) return;
        for (int i = 0; i < slots.length && i < counts.length; i++) {
            int slot = slots[i];
            if (slot < 0 || slot >= STORAGE_SLOTS) continue;
            try {
                BigInteger value = new BigInteger(counts[i]);
                syncedCounts[slot] = value.signum() < 0
                        ? BigInteger.ZERO : value.min(PagedPickaxeStorage.MAX_COUNT);
            } catch (NumberFormatException ignored) {
                syncedCounts[slot] = BigInteger.ZERO;
            }
        }
    }

    public void setVirtualCounts(String[] counts) {
        BigInteger[] parsed = new BigInteger[STORAGE_SLOTS];
        for (int i = 0; i < STORAGE_SLOTS; i++) {
            parsed[i] = BigInteger.ZERO;
            if (counts == null || i >= counts.length || counts[i] == null) continue;
            try {
                BigInteger value = new BigInteger(counts[i]);
                if (value.signum() > 0) parsed[i] = value.min(PagedPickaxeStorage.MAX_COUNT);
            } catch (NumberFormatException ignored) {
                parsed[i] = BigInteger.ZERO;
            }
        }
        this.syncedCounts = parsed;
    }

    /** 客户端收到液体格数据。 */
    public void setFluidCounts(String[] ids, String[] amounts) {
        fluids.setFrom(ids, amounts);
    }

    /** 客户端收到特殊条目全量。 */
    public void setSpecials(StorageSpecial[] entries) {
        List<StorageSpecial> list = new ArrayList<StorageSpecial>();
        if (entries != null) {
            for (StorageSpecial entry : entries) {
                if (entry != null && entry.isValid()) list.add(entry);
            }
        }
        this.specials = list;
    }

    /** 客户端收到特殊条目增量。 */
    public void applySpecialDelta(int[] removed, StorageSpecial[] changed) {
        List<StorageSpecial> list = new ArrayList<StorageSpecial>();
        for (StorageSpecial entry : specials) {
            boolean drop = false;
            if (removed != null) {
                for (int serial : removed) {
                    if (entry.serial() == serial) {
                        drop = true;
                        break;
                    }
                }
            }
            if (!drop) list.add(entry);
        }
        if (changed != null) {
            for (StorageSpecial entry : changed) {
                if (entry == null || !entry.isValid()) continue;
                boolean replaced = false;
                for (int i = 0; i < list.size(); i++) {
                    if (list.get(i).serial() == entry.serial()) {
                        list.set(i, entry);
                        replaced = true;
                        break;
                    }
                }
                if (!replaced) list.add(entry);
            }
        }
        this.specials = list;
    }

    public List<StorageSpecial> specials() { return specials; }

    /** 该格显示的特殊条目（液体/气体/热量/能量），没有则 null。 */
    public StorageSpecial specialAt(int slot) {
        // 格子里已经有物品时按普通物品格处理，避免物品卡死拿不出来。
        if (slot < 0 || slot >= STORAGE_SLOTS || !container.prototype(slot).isEmpty()) return null;
        for (StorageSpecial special : specials) {
            // 只认当前页的条目：客户端在页码同步到达前可能还留着上一页的列表，按页过滤可避免幽灵格。
            if (special.slot() == slot && special.page() == page) return special;
        }
        return null;
    }

    public boolean isSpecialSlot(int slot) {
        if (slot < 0 || slot >= STORAGE_SLOTS) return false;
        if (!container.prototype(slot).isEmpty()) return false;
        if (PagedPickaxeStorage.isSpecialSlot(pickaxe, page, slot)) return true;
        return specialAt(slot) != null;
    }

    /**
     * 服务端：把当前页的槽位内容、真实数量、液体、特殊条目一次性全量下发。
     * 只在服务端调用；客户端调用不会做任何事。
     */
    public void syncStorage() {
        if (player.level.isClientSide || pickaxe.isEmpty()) return;
        if (!(player instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity serverPlayer = (ServerPlayerEntity) player;
        if (serverPlayer.hasDisconnected()) return;
        fluids.reload();
        super.broadcastChanges();
        String[] counts = container.countStrings();
        lastSentCounts = counts;
        ModNetwork.sendStorageCounts(serverPlayer, containerId, page, counts);
        String[] ids = fluids.ids();
        String[] amounts = fluids.amounts();
        lastFluidSignature = signature(ids, amounts);
        ModNetwork.sendFluidCounts(serverPlayer, containerId, ids, amounts);
        StorageSpecial[] built = specialsForSync();
        lastSpecialSignature = specialSignature(built);
        List<StorageSpecial> list = new ArrayList<StorageSpecial>();
        for (StorageSpecial entry : built) list.add(entry);
        specials = list;
        ModNetwork.sendSpecials(serverPlayer, containerId, built);
    }

    private StorageSpecial[] specialsForSync() {
        if (isFiltered()) return new StorageSpecial[0];
        return buildSpecials();
    }

    private static String signature(String[] ids, String[] amounts) {
        StringBuilder sb = new StringBuilder();
        if (ids != null) {
            for (String id : ids) sb.append(id).append('|');
        }
        sb.append('#');
        if (amounts != null) {
            for (String amount : amounts) sb.append(amount).append('|');
        }
        return sb.toString();
    }

    private static String specialSignature(StorageSpecial[] entries) {
        StringBuilder sb = new StringBuilder();
        if (entries == null) return "";
        for (StorageSpecial entry : entries) {
            if (entry == null) continue;
            sb.append(entry.kind()).append(':').append(entry.slot()).append(':')
                    .append(entry.id()).append(':').append(entry.amount()).append('|');
        }
        return sb.toString();
    }

    /* ---------------- 特殊条目 ---------------- */

    /**
     * 服务端生成条目并分配到空格：液体优先，其次气体、热量、能量。
     * 特殊条目在 NBT 中固定页/格：首次出现时分配，之后换页不再重复出现。
     */
    public StorageSpecial[] buildSpecials() {
        // 没有萝莉镐时不做任何 NBT 分配，避免把共享的 ItemStack.EMPTY 写脏。
        if (pickaxe.isEmpty()) return new StorageSpecial[0];
        ListNBT layout = layout();
        List<StorageSpecial> out = new ArrayList<StorageSpecial>();

        // 1) 液体：每种液体占一格，格内显示液体本身与真实数量。
        for (int i = 0; i < fluids.size(); i++) {
            Fluid fluid = fluids.fluid(i);
            if (fluid == Fluids.EMPTY) continue;
            ResourceLocation key = Registry.FLUID.getKey(fluid);
            if (key == null) continue;
            String id = key.toString();
            CompoundNBT entry = assign(layout, StorageSpecial.FLUID, id);
            if (entry != null && entry.getInt("Page") == page) {
                out.add(new StorageSpecial(StorageSpecial.FLUID, entry.getInt("Slot"), page, i,
                        id, new FluidStack(fluid, 1).getDisplayName().getString(),
                        fluids.amount(i).toString()));
            }
        }

        // 2) 气体：纯数据实现（不引用 Mekanism 类型），未安装通用机械时也能显示。
        for (LoliGasStorage.Entry gas : LoliGasStorage.listEntries(pickaxe)) {
            if (gas == null || gas.isEmpty()) continue;
            CompoundNBT entry = assign(layout, StorageSpecial.GAS, gas.gasId());
            if (entry != null && entry.getInt("Page") == page) {
                out.add(new StorageSpecial(StorageSpecial.GAS, entry.getInt("Slot"), page, -1,
                        gas.gasId(), gas.gasId(), gas.amount().toString()));
            }
        }

        // 3) 热量。
        java.math.BigDecimal heat = LoliHeatStorage.amount(pickaxe);
        if (heat.signum() > 0) {
            CompoundNBT entry = assign(layout, StorageSpecial.HEAT, "heat");
            if (entry != null && entry.getInt("Page") == page) {
                out.add(new StorageSpecial(StorageSpecial.HEAT, entry.getInt("Slot"), page, -1,
                        "", "热量", heat.toString()));
            }
        }

        // 4) 能量：无限电池/氪金萝莉始终显示一格。
        CompoundNBT energy = assign(layout, StorageSpecial.ENERGY, "energy");
        if (energy != null && energy.getInt("Page") == page) {
            out.add(new StorageSpecial(StorageSpecial.ENERGY, energy.getInt("Slot"), page, -1,
                    "", "能量", "∞ FE"));
        }

        // 5) 清掉已经消失的占位（液体被抽空 / 气体用尽 / 热量归零），避免死格。
        Set<String> alive = new HashSet<String>();
        for (int i = 0; i < fluids.size(); i++) {
            ResourceLocation key = Registry.FLUID.getKey(fluids.fluid(i));
            if (key != null) alive.add(StorageSpecial.FLUID + ":" + key);
        }
        for (LoliGasStorage.Entry gas : LoliGasStorage.listEntries(pickaxe)) {
            if (gas != null && !gas.isEmpty()) alive.add(StorageSpecial.GAS + ":" + gas.gasId());
        }
        if (heat.signum() > 0) alive.add(StorageSpecial.HEAT + ":heat");
        alive.add(StorageSpecial.ENERGY + ":energy");
        for (int i = layout.size() - 1; i >= 0; i--) {
            CompoundNBT entry = layout.getCompound(i);
            if (!alive.contains(entry.getInt("Kind") + ":" + entry.getString("Id"))) {
                layout.remove(i);
            }
        }
        pickaxe.getOrCreateTag().put(TAG_LAYOUT, layout);
        return out.toArray(new StorageSpecial[0]);
    }

    private ListNBT layout() {
        CompoundNBT tag = pickaxe.getOrCreateTag();
        return tag.getList(TAG_LAYOUT, 10);
    }

    private CompoundNBT assign(ListNBT layout, int kind, String id) {
        for (int i = 0; i < layout.size(); i++) {
            CompoundNBT entry = layout.getCompound(i);
            if (entry.getInt("Kind") == kind && entry.getString("Id").equals(id)) return entry;
        }
        int slot = firstEmpty(layout);
        if (slot < 0) return null;
        CompoundNBT entry = new CompoundNBT();
        entry.putInt("Kind", kind);
        entry.putString("Id", id);
        entry.putInt("Page", page);
        entry.putInt("Slot", slot);
        layout.add(entry);
        return entry;
    }

    private int firstEmpty(ListNBT layout) {
        // 过滤态下 container 只是显示副本，分配特殊格必须看真实页内容，否则会把特殊格压到有物品的格子上。
        LoliStorageContainer real = null;
        if (isFiltered()) {
            real = new LoliStorageContainer();
            PagedPickaxeStorage.loadVirtual(pickaxe, page, real);
        }
        for (int slot = 0; slot < STORAGE_SLOTS; slot++) {
            ItemStack content = real == null ? container.prototype(slot) : real.prototype(slot);
            if (!content.isEmpty()) continue;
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

    /** 服务端把特殊条目置顶，链接方块输出时优先取它。 */
    public void prioritizeSpecial(int kind, String id) {
        if (pickaxe.isEmpty() || id == null || isFiltered()) return;
        // 只允许操作当前页真实存在的条目，避免客户端用伪造 kind/id 反复触发全量重建与发包。
        boolean exists = false;
        for (StorageSpecial special : specials) {
            if (special.kind() == kind && id.equals(special.id())) {
                exists = true;
                break;
            }
        }
        if (!exists) return;
        if (kind == StorageSpecial.FLUID) {
            Fluid fluid = LoliFluidStorage.byKey(id);
            if (fluid == Fluids.EMPTY) return;
            LoliFluidStorage.prioritize(pickaxe, fluid);
            fluids.reload();
        } else if (kind == StorageSpecial.GAS) {
            LoliGasStorage.prioritize(pickaxe, id);
        } else {
            return;
        }
        syncStorage();
    }

    /** 服务端把特殊条目移动到目标页/格，并写回 NBT。 */
    public void moveSpecial(int kind, String id, int page, int slot) {
        if (pickaxe.isEmpty() || id == null || isFiltered()) return;
        if (kind < StorageSpecial.FLUID || kind > StorageSpecial.ENERGY) return;
        if (slot < 0 || slot >= STORAGE_SLOTS) return;
        int targetPage = PagedPickaxeStorage.clampPage(page);
        // 普通萝莉的页数由升级等级决定，超出上限的页码直接忽略。
        if (!PagedPickaxeStorage.unlimitedPages(pickaxe) && targetPage > maxPage()) return;
        // 目标页就是当前页时，不能把特殊条目压到已有物品的格子上（否则会出现拿不出来的幽灵格）。
        if (targetPage == this.page && !container.prototype(slot).isEmpty()) return;
        ListNBT layout = layout();
        CompoundNBT moving = null;
        for (int i = 0; i < layout.size(); i++) {
            CompoundNBT entry = layout.getCompound(i);
            if (entry.getInt("Kind") == kind && entry.getString("Id").equals(id)) {
                moving = entry;
                break;
            }
        }
        if (moving == null) return;
        // 目标页/格已被别的条目占用时不允许覆盖。
        for (int i = 0; i < layout.size(); i++) {
            CompoundNBT entry = layout.getCompound(i);
            if (entry.getInt("Page") == targetPage && entry.getInt("Slot") == slot
                    && (entry.getInt("Kind") != kind || !entry.getString("Id").equals(id))) {
                return;
            }
        }
        moving.putInt("Page", targetPage);
        moving.putInt("Slot", slot);
        pickaxe.getOrCreateTag().put(TAG_LAYOUT, layout);
        syncStorage();
    }

    /** 服务端统一结算特殊格点击。 */
    public void handleSpecialClick(int slotId, int button, PlayerEntity player) {
        // 包里的槽位/按键一律当不可信输入：越界直接忽略，不抛异常。
        if (player == null || pickaxe.isEmpty() || isFiltered()) return;
        if (slotId < 0 || slotId >= STORAGE_SLOTS) return;
        if (button < 0 || button > 2) return;
        StorageSpecial special = specialAt(slotId);
        if (special == null) return;
        ItemStack carried = com.anotherstar.lolipickaxe.util.ContainerCarried.get(this);

        if (special.kind() == StorageSpecial.FLUID) {
            Fluid fluid = LoliFluidStorage.byKey(special.id());
            if (fluid == Fluids.EMPTY) return;
            int index = -1;
            for (int i = 0; i < fluids.size(); i++) {
                if (fluids.fluid(i) == fluid) {
                    index = i;
                    break;
                }
            }
            if (index < 0) return;
            LoliFluidContainer.BucketResult result;
            if (carried.getItem() == Items.BUCKET) {
                result = fluids.fillBucketResult(index, carried, player);
            } else {
                result = fluids.drainBucketResult(index, carried, player);
            }
            if (!result.success()) return;
            com.anotherstar.lolipickaxe.util.ContainerCarried.set(this, result.carried());
            fluids.reload();
            syncStorage();
            return;
        }

        if (button == 0 && carried.isEmpty()) {
            prioritizeSpecial(special.kind(), special.id());
        }
    }

    /* ---------------- 容器交互 ---------------- */

    @Override
    public ItemStack clicked(int slotId, int button, ClickType clickType, PlayerEntity player) {
        StorageSpecial special = specialAt(slotId);
        if (special != null) {
            handleSpecialClick(slotId, button, player);
            return com.anotherstar.lolipickaxe.util.ContainerCarried.get(this);
        }
        // 搜索过滤时容器里只是「压缩后的显示副本」，任何取出/放入都不会写回 NBT：
        // 取出会变成复制，放入会直接丢失。这里统一拦掉储藏格的点击（背包格照常）。
        if (isFiltered() && slotId >= 0 && slotId < STORAGE_SLOTS) {
            return com.anotherstar.lolipickaxe.util.ContainerCarried.get(this);
        }
        // 光标上有东西、且目标格是「不同种物品」时，原版交换只把显示数量（≤127）还给玩家，
        // 会把整格 BigInteger 真实数量销毁。这里再兜一层（Slot#mayPlace 之外）。
        if (clickType == ClickType.PICKUP
                && slotId >= 0 && slotId < STORAGE_SLOTS
                && !com.anotherstar.lolipickaxe.util.ContainerCarried.get(this).isEmpty()
                && !container.mayReplace(slotId, com.anotherstar.lolipickaxe.util.ContainerCarried.get(this))) {
            return com.anotherstar.lolipickaxe.util.ContainerCarried.get(this);
        }
        return super.clicked(slotId, button, clickType, player);
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (pickaxe.isEmpty() || player.level.isClientSide || !(player instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity serverPlayer = (ServerPlayerEntity) player;
        if (serverPlayer.hasDisconnected()) return;
        if (serverPlayer.tickCount % 10 != 0) return;
        // 液体是直接写 NBT 的（链接方块、桶交互），每 10 tick 重读一次，界面上的储量才不会停在旧值。
        fluids.reload();
        String[] counts = container.countStrings();
        if (lastSentCounts == null) {
            lastSentCounts = counts;
            ModNetwork.sendStorageCounts(serverPlayer, containerId, page, counts);
        } else if (!Arrays.equals(counts, lastSentCounts)) {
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
                ModNetwork.sendStorageDelta(serverPlayer, containerId,
                        Arrays.copyOf(slots, n), Arrays.copyOf(changed, n));
            }
            lastSentCounts = counts;
        }
        String[] ids = fluids.ids();
        String[] amounts = fluids.amounts();
        String fluidSignature = signature(ids, amounts);
        if (!fluidSignature.equals(lastFluidSignature)) {
            lastFluidSignature = fluidSignature;
            ModNetwork.sendFluidCounts(serverPlayer, containerId, ids, amounts);
        }
        StorageSpecial[] built = specialsForSync();
        String specialSignature = specialSignature(built);
        if (!specialSignature.equals(lastSpecialSignature)) {
            lastSpecialSignature = specialSignature;
            List<StorageSpecial> list = new ArrayList<StorageSpecial>();
            for (StorageSpecial entry : built) list.add(entry);
            specials = list;
            ModNetwork.sendSpecials(serverPlayer, containerId, built);
        }
    }

    @Override
    public void removed(PlayerEntity player) {
        super.removed(player);
        if (!player.level.isClientSide && !pickaxe.isEmpty() && !isFiltered()) {
            PagedPickaxeStorage.saveVirtual(pickaxe, page, container);
        }
    }

    @Override
    public boolean stillValid(PlayerEntity player) { return true; }

    /**
     * Shift+左/右键快速移动。
     * 储藏格 -> 背包：只搬背包当前放得下的数量，避免一次搬 1e100 造成卡顿。
     * 背包 -> 储藏格：同类合并到 BigInteger 计数，没有同类则占用空格。
     */
    @Override
    public ItemStack quickMoveStack(PlayerEntity player, int index) {
        // 搜索过滤状态下容器只是显示副本，任何移动都不会写回 NBT：直接拒绝，避免复制/丢失。
        if (isFiltered()) return ItemStack.EMPTY;
        if (index < 0 || index >= this.slots.size()) return ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        // 特殊格（液体/气体/热量/能量）不是物品格，永远不参与快速移动。
        if (index < STORAGE_SLOTS && specialAt(index) != null) return ItemStack.EMPTY;

        ItemStack moved = index < STORAGE_SLOTS ? moveOutOfStorage(index) : moveIntoStorage(slot);
        if (!moved.isEmpty()) {
            slot.setChanged();
            container.setChanged();
            broadcastChanges();
            if (player instanceof ServerPlayerEntity) {
                ServerPlayerEntity serverPlayer = (ServerPlayerEntity) player;
                // 立刻下发全量数量，避免客户端要等最多 10 tick 才刷新数字。
                String[] counts = container.countStrings();
                lastSentCounts = counts;
                ModNetwork.sendStorageCounts(serverPlayer, containerId, page, counts);
            }
        }
        return moved;
    }

    /** 1.16.5 没有 ItemStack#copyWithCount，用 copy + setCount 等价实现。 */
    private static ItemStack withCount(ItemStack stack, int count) {
        ItemStack copy = stack.copy();
        copy.setCount(count);
        return copy;
    }

    private ItemStack moveOutOfStorage(int slotIndex) {
        BigInteger real = container.count(slotIndex);
        if (real.signum() <= 0) return ItemStack.EMPTY;
        ItemStack one = container.prototype(slotIndex).copy();
        if (one.isEmpty()) return ItemStack.EMPTY;
        one.setCount(1);
        int max = Math.max(1, one.getMaxStackSize());
        PlayerInventory inventory = player.inventory;
        BigInteger remaining = real;
        for (int i = 0; i < 36 && remaining.signum() > 0; i++) {
            ItemStack target = inventory.getItem(i);
            int space;
            if (target.isEmpty()) {
                space = max;
            } else if (ItemStack.isSameIgnoreDurability(target, one)) {
                space = max - target.getCount();
            } else {
                continue;
            }
            if (space <= 0) continue;
            int take = remaining.min(BigInteger.valueOf(space)).intValue();
            if (target.isEmpty()) {
                inventory.setItem(i, withCount(one, take));
            } else {
                target.grow(take);
            }
            remaining = remaining.subtract(BigInteger.valueOf(take));
        }
        int moved = real.subtract(remaining).min(BigInteger.valueOf(Integer.MAX_VALUE)).intValue();
        if (moved <= 0) return ItemStack.EMPTY;
        // 先确定能搬多少再扣储藏室，扣掉的量与放进背包的量完全一致，不会复制也不会丢。
        container.removeItem(slotIndex, moved);
        inventory.setChanged();
        return withCount(one, moved);
    }

    private ItemStack moveIntoStorage(Slot slot) {
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        // 萝莉镐不能放进自己的仓库（避免物品消失）；可以放进别的萝莉仓库。
        // 终极（四级）的萝莉镐防遗失，任何普通仓库都不接收。
        if (stack.getItem() instanceof SmallLoliPickaxeItem) {
            boolean same = stack == pickaxe || ItemStack.isSameIgnoreDurability(stack, pickaxe);
            if (same) return ItemStack.EMPTY;
            if (Factorial.level(stack) >= 6) return ItemStack.EMPTY;
            // 与 Slot#mayPlace 保持一致：别人绑定的萝莉不能靠 Shift 移动绕过限制塞进来。
            if (Factorial.belongsToOther(stack, player)) return ItemStack.EMPTY;
        }

        ItemStack prototype = stack.copy();
        prototype.setCount(1);
        BigInteger remaining = BigInteger.valueOf(stack.getCount());
        for (int i = 0; i < STORAGE_SLOTS && remaining.signum() > 0; i++) {
            if (isSpecialSlot(i)) continue;
            BigInteger have = container.count(i);
            ItemStack existing = container.prototype(i);
            if (have.signum() > 0 && !ItemStack.isSameIgnoreDurability(existing, prototype)) continue;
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
        return withCount(prototype, moved);
    }
}
