package com.anotherstar.lolipickaxe.menu;

import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import com.anotherstar.lolipickaxe.storage.LoliFluidContainer;
import com.anotherstar.lolipickaxe.storage.LoliFluidStorage;
import com.anotherstar.lolipickaxe.storage.LoliGasStorage;
import com.anotherstar.lolipickaxe.storage.LoliHeatStorage;
import com.anotherstar.lolipickaxe.storage.StorageSpecial;
import com.anotherstar.lolipickaxe.storage.FluidSlotHandler;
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
        // 储物室数据在服务端的文件仓库里；客户端只靠服务端同步，不能自己去读，
        // 否则客户端会给物品编出一个假编号并往 config 目录写文件。
        boolean serverSide = !inventory.player.level().isClientSide();
        this.page = serverSide ? PagedPickaxeStorage.curPage(pickaxe) : 0;
        this.container = new LoliStorageContainer();
        if (serverSide) {
            // 编号必须在有玩家时生成（取第一个打开储物室的人），之后再也不会变。
            com.anotherstar.lolipickaxe.storage.LoliStoreRepository.ensureId(pickaxe, player.getUUID());
            PagedPickaxeStorage.loadVirtual(pickaxe, page, container);
        }
        this.fluids.bind(pickaxe);

        for (int i = 0; i < STORAGE_SLOTS; i++) {
            final int slotIndex = i;
            addSlot(new Slot(container, i, 8 + (i % 9) * 18, 8 + (i / 9) * 18) {
                /** 不允许放入自己；四级（终极）防遗失，任何普通仓库都不接收。 */
                @Override public boolean mayPlace(ItemStack stack) {
                    if (isSpecialSlot(slotIndex)) return false;
                    if (isFiltered()) return false;
                    // 非同种物品不能覆盖整格：原版交换只把「显示数量」（≤127）还给玩家，
                    // 直接覆盖会把整格 BigInteger 真实数量销毁，这里直接拒绝。
                    if (!LoliPickaxeMenu.this.container.mayReplace(slotIndex, stack)) return false;
                    if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return true;
                    if (ItemStack.isSameItemSameComponents(stack, pickaxe)) return false;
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

            /** 客户端收到页码同步：钳到安全区间，并丢掉上一页的高精度数量，等待服务端全量覆盖。 */
            @Override public void set(int value) {
                int next = PagedPickaxeStorage.clampPage(value);
                if (next == page) return;
                page = next;
                // 不要清空真实数量：清掉后客户端会回退到容器显示值（被钳到 127），
                // 在服务端新数量包到达前会一直显示 127。
                // 服务端切页会立刻重发全量数量包覆盖。
            }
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
            // 只认当前页的条目：客户端在页码同步到达前可能还留着上一页的列表，按页过滤可避免幽灵格。
            if (special.slot() == slot && special.page() == page) return special;
        }
        return null;
    }

    /** 是否是特殊条目保留格（即使当前被物品占用，也不允许再放入物品）。 */
    public boolean isSpecialSlot(int slot) {
        if (slot < 0 || slot >= STORAGE_SLOTS) return false;
        for (StorageSpecial special : specials) {
            if (special.slot() == slot && special.page() == page) return true;
        }
        return false;
    }

    public void setSpecials(StorageSpecial[] entries) {
        specialBySerial.clear();
        if (entries != null) {
            for (StorageSpecial e : entries) {
                if (e == null || !e.isValid()) continue;
                specialBySerial.put(e.serial(), e);
            }
        }
        rebuildSpecials();
        this.lastSpecialSignature = signature(entries);
    }

    /** 客户端应用特殊条目增量。 */
    public void applySpecialDelta(int[] removed, StorageSpecial[] changed) {
        if (removed != null) {
            for (int serial : removed) specialBySerial.remove(serial);
        }
        if (changed != null) {
            for (StorageSpecial e : changed) {
                if (e == null || !e.isValid()) continue;
                specialBySerial.put(e.serial(), e);
            }
        }
        rebuildSpecials();
    }

    private void rebuildSpecials() {
        this.specials = new java.util.ArrayList<>(specialBySerial.values());
    }

    public java.util.List<StorageSpecial> specials() { return specials; }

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
            var fluid = com.anotherstar.lolipickaxe.storage.LoliFluidStorage.byKey(id);
            if (fluid == net.minecraft.world.level.material.Fluids.EMPTY) return;
            com.anotherstar.lolipickaxe.storage.LoliFluidStorage.prioritize(pickaxe, fluid);
            fluids.reload();
        } else if (kind == StorageSpecial.GAS) {
            com.anotherstar.lolipickaxe.storage.LoliGasStorage.prioritize(pickaxe, id);
        } else {
            return;
        }
        broadcastChanges();
        if (player instanceof ServerPlayer sp) {
            ModNetwork.sendSpecials(sp, containerId, buildSpecials());
        }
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
        net.minecraft.nbt.ListTag layout = layout();
        net.minecraft.nbt.CompoundTag target = null;
        net.minecraft.nbt.CompoundTag moving = null;
        for (int i = 0; i < layout.size(); i++) {
            net.minecraft.nbt.CompoundTag e = layout.getCompound(i);
            if (e.getInt("Kind") == kind && e.getString("Id").equals(id)) moving = e;
            if (e.getInt("Page") == targetPage && e.getInt("Slot") == slot) target = e;
        }
        if (moving == null || target != null) return;
        moving.putInt("Page", targetPage);
        moving.putInt("Slot", slot);
        com.anotherstar.lolipickaxe.storage.LoliStoreRepository.load(pickaxe, null)
                .put("LoliSpecialLayout", layout);
        com.anotherstar.lolipickaxe.storage.LoliStoreRepository.flush(pickaxe);
        broadcastChanges();
        if (player instanceof ServerPlayer sp) {
            ModNetwork.sendSpecials(sp, containerId, buildSpecials());
        }
    }

    /** 服务端认可的页码上限：普通萝莉按升级等级，氪金/阶乘集合按 MAX_PAGE。 */
    public int maxPage() {
        if (pickaxe.isEmpty()) return 0;
        int pages = PagedPickaxeStorage.pageCount(pickaxe);
        if (pages <= 0) return 0;
        return Math.min(pages - 1, PagedPickaxeStorage.MAX_PAGE);
    }

    /**
     * 服务端生成条目并分配到空格；液体优先，其次气体、热量、能量。
     * 特殊条目在 NBT 中固定页/格：首次出现时分配，之后换页不再重复出现。
     * 服务端与客户端（经同步包）用的是同一份布局，避免出现「服务端有物品、客户端显示特殊格」的幽灵格。
     */
    public StorageSpecial[] buildSpecials() {
        net.minecraft.nbt.ListTag layout = layout();
        // 1) 先算出当前真实存在的条目（顺序与原实现一致：液体 -> 气体 -> 热量 -> 能量）。
        java.util.List<String[]> fluidEntries = new java.util.ArrayList<>();
        for (int i = 0; i < fluids.size(); i++) {
            var fluid = fluids.fluid(i);
            if (fluid == net.minecraft.world.level.material.Fluids.EMPTY) continue;
            fluidEntries.add(new String[] {
                    net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(fluid).toString(),
                    fluid.getFluidType().getDescription().getString(),
                    fluids.amount(i).toString()});
        }
        // 气体只按「注册名 + 数量」显示：LoliGasStorage 是纯数据实现，
        // 这里不引用任何 Mekanism 类型，未安装通用机械时打开储物室也不会触发 NoClassDefFoundError。
        java.util.List<String[]> gasEntries = new java.util.ArrayList<>();
        for (LoliGasStorage.Entry gas : LoliGasStorage.listEntries(pickaxe)) {
            gasEntries.add(new String[] {gas.gasId(), gas.gasId(), gas.amount().toString()});
        }
        var heat = LoliHeatStorage.amount(pickaxe);
        boolean hasHeat = heat.signum() > 0;

        // 2) 清掉已经消失的占位（液体被抽空 / 气体用尽 / 热量归零）。
        //    不清理的话这些格子在 PagedPickaxeStorage.insert 里会永久被当作特殊格跳过，变成死格。
        java.util.Set<String> alive = new java.util.HashSet<>();
        for (String[] e : fluidEntries) alive.add(StorageSpecial.FLUID + ":" + e[0]);
        for (String[] e : gasEntries) alive.add(StorageSpecial.GAS + ":" + e[0]);
        if (hasHeat) alive.add(StorageSpecial.HEAT + ":heat");
        // 无限能量格：只有「阶乘集合」达到满级后才存在，否则连占位都不保留。
        boolean energyUnlocked = com.anotherstar.lolipickaxe.core.Factorial.level(pickaxe)
                >= com.anotherstar.lolipickaxe.item.UpgradeType.FACTORIAL.maxLevel;
        if (energyUnlocked) alive.add(StorageSpecial.ENERGY + ":energy");
        for (int i = layout.size() - 1; i >= 0; i--) {
            net.minecraft.nbt.CompoundTag e = layout.getCompound(i);
            if (!alive.contains(e.getInt("Kind") + ":" + e.getString("Id"))) layout.remove(i);
        }

        // 3) 分配/复用占位，只把「当前页」的条目发给客户端。
        java.util.List<StorageSpecial> out = new java.util.ArrayList<>();
        for (int f = 0; f < fluidEntries.size(); f++) {
            String[] e = fluidEntries.get(f);
            net.minecraft.nbt.CompoundTag entry = assign(layout, StorageSpecial.FLUID, e[0]);
            if (entry != null && entry.getInt("Page") == page) {
                out.add(new StorageSpecial(StorageSpecial.FLUID, entry.getInt("Slot"), page, f,
                        e[0], e[1], e[2]));
            }
        }
        for (String[] e : gasEntries) {
            net.minecraft.nbt.CompoundTag entry = assign(layout, StorageSpecial.GAS, e[0]);
            if (entry != null && entry.getInt("Page") == page) {
                out.add(new StorageSpecial(StorageSpecial.GAS, entry.getInt("Slot"), page, -1,
                        e[0], e[1], e[2]));
            }
        }
        if (hasHeat) {
            net.minecraft.nbt.CompoundTag entry = assign(layout, StorageSpecial.HEAT, "heat");
            if (entry != null && entry.getInt("Page") == page) {
                out.add(new StorageSpecial(StorageSpecial.HEAT, entry.getInt("Slot"), page, -1,
                        "", "热量", heat.toString()));
            }
        }
        if (energyUnlocked) {
            net.minecraft.nbt.CompoundTag energy = assign(layout, StorageSpecial.ENERGY, "energy");
            if (energy != null && energy.getInt("Page") == page) {
                out.add(new StorageSpecial(StorageSpecial.ENERGY, energy.getInt("Slot"), page, -1,
                        "", "能量", "∞ FE"));
            }
        }
        com.anotherstar.lolipickaxe.storage.LoliStoreRepository.load(pickaxe, null)
                .put("LoliSpecialLayout", layout);
        com.anotherstar.lolipickaxe.storage.LoliStoreRepository.flush(pickaxe);
        return out.toArray(new StorageSpecial[0]);
    }

    /**
     * 下发给客户端的特殊条目。
     * 过滤态下显示容器是「压缩副本」，绝对格号已经和真实页对不上，此时不画特殊格，
     * 否则液体/能量图标会盖在过滤出来的物品上，点上去还会命中不存在的特殊格。
     */
    private StorageSpecial[] specialsForSync() {
        if (isFiltered()) return new StorageSpecial[0];
        return buildSpecials();
    }

    private net.minecraft.nbt.ListTag layout() {
        return com.anotherstar.lolipickaxe.storage.LoliStoreRepository.load(pickaxe, null)
                .getList("LoliSpecialLayout", 10);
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
        // 过滤态下 container 只是显示副本，分配特殊格必须看真实页内容，否则会把特殊格压到有物品的格子上。
        LoliStorageContainer real = null;
        if (isFiltered()) {
            real = new LoliStorageContainer();
            if (!player.level().isClientSide()) PagedPickaxeStorage.loadVirtual(pickaxe, page, real);
        }
        for (int slot = 0; slot < STORAGE_SLOTS; slot++) {
            ItemStack content = real == null ? container.prototype(slot) : real.prototype(slot);
            if (!content.isEmpty()) continue;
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
        if (entries == null) return "";
        for (StorageSpecial e : entries) {
            if (e == null) continue;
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
        if (isFiltered() || pickaxe.isEmpty()) return;
        if (page < 0 || page > PagedPickaxeStorage.MAX_PAGE) return;
        PagedPickaxeStorage.saveVirtual(pickaxe, page, container);
    }

    public ItemStack pickaxe() { return pickaxe; }

    /**
     * 切页。页码先由服务端钳制（客户端传来的数字不可信），然后立刻重发全量同步包：
     * 只靠 broadcastChanges 里每 10 tick 的增量，客户端会停在上一个页面的内容上，
     * 表现就是「改页数必须重新打开界面才生效」。
     */
    public void setPage(int page) {
        int target = PagedPickaxeStorage.clampPage(page);
        this.page = target;
        // 有搜索词时按新页重建过滤后的显示副本，否则会出现「界面还是过滤态、内容却是整页」的错位。
        applyFilter();
        // 保留旧的真实数量，等服务端全量包覆盖；清空会回退到 127。
        lastSentCounts = null;
        lastFluidSignature = null;
        lastSpecialMap = null;
        lastSpecialSignature = null;
        specials = new java.util.ArrayList<>();
        specialBySerial.clear();
        syncStorage();
    }

    /**
     * 服务端：把当前页的槽位内容、真实数量、液体、特殊条目一次性全量下发。
     * 只在服务端调用；客户端调用不会做任何事。
     */
    public void syncStorage() {
        if (player.level().isClientSide() || pickaxe.isEmpty()) return;
        // 液体是直接写 NBT 的，先把视图重读一遍，否则桶交互后界面上的储量会是旧值。
        fluids.reload();
        super.broadcastChanges();
        if (!(player instanceof ServerPlayer sp) || sp.hasDisconnected()) return;
        String[] counts = container.countStrings();
        lastSentCounts = counts;
        ModNetwork.sendStorageCounts(sp, containerId, page, counts);
        String[] ids = fluids.ids();
        String[] amounts = fluids.amounts();
        lastFluidSignature = String.join("|", ids) + "#" + String.join("|", amounts);
        ModNetwork.sendFluidCounts(sp, containerId, ids, amounts);
        StorageSpecial[] built = specialsForSync();
        java.util.Map<Integer, StorageSpecial> current = new java.util.HashMap<>();
        for (StorageSpecial e : built) current.put(e.serial(), e);
        lastSpecialMap = current;
        specials = new java.util.ArrayList<>(current.values());
        lastSpecialSignature = signature(built);
        ModNetwork.sendSpecials(sp, containerId, built);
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
        // 搜索词只用于显示，长度与包上限一致，避免被超长字符串拖慢逐格名称比较。
        if (next.length() > 64) next = next.substring(0, 64);
        if (next.equals(search)) return;
        if (search.isEmpty() && !next.isEmpty()) savePage();
        search = next;
        applyFilter();
        // 保留旧的真实数量，等服务端全量包覆盖；清空会回退到 127。
        lastSentCounts = null;
        lastFluidSignature = null;
        lastSpecialMap = null;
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
            if (!proto.getHoverName().getString().toLowerCase(java.util.Locale.ROOT).contains(search)) continue;
            container.setRaw(target++, proto, source.count(i));
        }
    }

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
                java.math.BigInteger value = new java.math.BigInteger(counts[i]);
                syncedCounts[slot] = value.signum() < 0
                        ? java.math.BigInteger.ZERO
                        : value.min(PagedPickaxeStorage.MAX_COUNT);
            } catch (NumberFormatException ignored) {
                syncedCounts[slot] = java.math.BigInteger.ZERO;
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

    /** 服务端统一结算特殊格点击。 */
    public void handleSpecialClick(int slotId, int button, Player player) {
        // 包里的槽位/按键一律当不可信输入：越界直接忽略，不抛异常。
        if (player == null || pickaxe.isEmpty() || isFiltered()) return;
        if (slotId < 0 || slotId >= STORAGE_SLOTS) return;
        if (button < 0 || button > 2) return;
        StorageSpecial special = specialAt(slotId);
        if (special == null) return;
        ItemStack carried = getCarried();

        if (special.kind() == StorageSpecial.FLUID) {
            var fluid = com.anotherstar.lolipickaxe.storage.LoliFluidStorage.byKey(special.id());
            if (fluid == net.minecraft.world.level.material.Fluids.EMPTY) return;
            var handler = new FluidSlotHandler(pickaxe, fluid);

            // 只通过物品的 IFluidHandlerItem 能力交互，不猜桶。
            // NeoForge 1.21 的能力查询直接返回实例（可为 null），没有 LazyOptional。
            net.neoforged.neoforge.fluids.capability.IFluidHandlerItem itemHandler =
                    carried.copyWithCount(1).getCapability(
                            net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM);
            if (itemHandler != null) {
                // 先判断能不能“完全装满/完全倒空”，避免只转移一部分。
                net.neoforged.neoforge.fluids.FluidStack content = itemHandler.getFluidInTank(0);
                boolean emptyContainer = content.isEmpty();
                int needed = emptyContainer ? itemHandler.getTankCapacity(0) : content.getAmount();
                // 手持空容器：要从储物室取液 → 需要储量足够；
                // 手持满容器：要往储物室倒液 → 需要剩余空间足够。
                if (emptyContainer && needed > handler.storedAmount()) return;
                if (!emptyContainer && needed > handler.space()) return;

                ItemStack produced = ItemStack.EMPTY;
                if (!emptyContainer) {
                    // 倒空容器：先模拟抽取，储物室确认接收后再真正从容器里扣掉，避免漏液。
                    net.neoforged.neoforge.fluids.FluidStack simulated = itemHandler.drain(needed,
                            net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE);
                    if (!simulated.isEmpty()) {
                        int accepted = handler.fill(simulated,
                                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                        if (accepted > 0) {
                            itemHandler.drain(accepted,
                                    net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                            produced = itemHandler.getContainer().copy();
                        }
                    }
                } else {
                    // 装满容器：从储物室抽同样的液体进去。
                    net.neoforged.neoforge.fluids.FluidStack want =
                            new net.neoforged.neoforge.fluids.FluidStack(fluid, needed);
                    int accepted = itemHandler.fill(want,
                            net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE);
                    if (accepted > 0) {
                        net.neoforged.neoforge.fluids.FluidStack taken = handler.drain(
                                new net.neoforged.neoforge.fluids.FluidStack(fluid, accepted),
                                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                        if (!taken.isEmpty() && itemHandler.fill(taken,
                                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE) > 0) {
                            produced = itemHandler.getContainer().copy();
                        }
                    }
                }
                if (!produced.isEmpty()) {
                    applyContainerResult(carried, produced, player);
                    syncAll(player);
                    return;
                }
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
        // 槽位内容与光标由 super.broadcastChanges 同步，数量/液体/特殊条目用全量包一次性覆盖。
        syncStorage();
    }

    @Override
    public void clicked(int slotId, int button, net.minecraft.world.inventory.ClickType clickType, Player player) {
        StorageSpecial special = specialAt(slotId);
        if (special != null) {
            handleSpecialClick(slotId, button, player);
            return;
        }
        // 搜索过滤时容器里只是「压缩后的显示副本」，任何取出/放入都不会写回 NBT：
        // 取出会变成复制，放入会直接丢失。这里统一拦掉储藏格的点击（背包格照常）。
        if (isFiltered() && slotId >= 0 && slotId < STORAGE_SLOTS) return;
        // 光标上有东西、且目标格是「不同种物品」时，原版交换只把显示数量（≤127）还给玩家，
        // 会把整格 BigInteger 真实数量销毁。这里再兜一层（Slot#mayPlace 之外）。
        if (clickType == net.minecraft.world.inventory.ClickType.PICKUP
                && slotId >= 0 && slotId < STORAGE_SLOTS
                && !getCarried().isEmpty()
                && !container.mayReplace(slotId, getCarried())) {
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (!pickaxe.isEmpty() && player instanceof ServerPlayer serverPlayer && serverPlayer.tickCount % 10 == 0) {
            // 液体是直接写 NBT 的（链接方块、桶交互），每 10 tick 重读一次，界面上的储量才不会停在旧值。
            fluids.reload();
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
            StorageSpecial[] built = specialsForSync();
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
            // 关界面时把因节流暂存的数据补写掉，保证退出游戏也不丢。
            com.anotherstar.lolipickaxe.storage.LoliStoreRepository.flushDirty();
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
        // 搜索过滤状态下容器只是显示副本，任何移动都不会写回 NBT：直接拒绝，避免复制/丢失。
        if (isFiltered()) return ItemStack.EMPTY;
        if (index < 0 || index >= this.slots.size()) return ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        // 特殊格（液体/气体/热量/能量）不是物品格，永远不参与快速移动。
        // 注意用 specialAt 而不是 isSpecialSlot：格子里已经有物品时按普通物品格处理，不能卡住取物。
        if (index < STORAGE_SLOTS && specialAt(index) != null) return ItemStack.EMPTY;

        ItemStack moved = index < STORAGE_SLOTS ? moveOutOfStorage(index) : moveIntoStorage(slot);
        if (!moved.isEmpty()) {
            slot.setChanged();
            container.setChanged();
            broadcastChanges();
            if (player instanceof ServerPlayer serverPlayer) {
                // 立刻下发全量数量，避免客户端要等最多 10 tick 才刷新数字。
                String[] counts = container.countStrings();
                lastSentCounts = counts;
                ModNetwork.sendStorageCounts(serverPlayer, containerId, page, counts);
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
        // 先确定能搬多少再扣储藏室，扣掉的量与放进背包的量完全一致，不会复制也不会丢。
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
            if (com.anotherstar.lolipickaxe.core.Factorial.level(stack) >= 6) return ItemStack.EMPTY;
            // 与 Slot#mayPlace 保持一致：别人绑定的萝莉不能靠 Shift 移动绕过限制塞进来。
            if (com.anotherstar.lolipickaxe.core.Factorial.belongsToOther(stack, player)) return ItemStack.EMPTY;
        }

        ItemStack prototype = stack.copy();
        prototype.setCount(1);
        BigInteger remaining = BigInteger.valueOf(stack.getCount());
        for (int i = 0; i < STORAGE_SLOTS && remaining.signum() > 0; i++) {
            if (isSpecialSlot(i)) continue;
            BigInteger have = container.count(i);
            ItemStack existing = container.prototype(i);
            if (have.signum() > 0 && !ItemStack.isSameItemSameComponents(existing, prototype)) continue;
            BigInteger space = PagedPickaxeStorage.stackCap(pickaxe).subtract(have);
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
