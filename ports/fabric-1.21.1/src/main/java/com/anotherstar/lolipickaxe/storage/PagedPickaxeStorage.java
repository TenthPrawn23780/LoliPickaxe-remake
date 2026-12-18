package com.anotherstar.lolipickaxe.storage;

import com.anotherstar.lolipickaxe.core.LoliValues;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;

import java.math.BigInteger;
import com.anotherstar.lolipickaxe.core.Factorial;

/** 分页 NBT 读写：tag.Pages.CurPage / tag.Pages.PageList[].Items[] / tag.Blacklist[]。 */
public final class PagedPickaxeStorage {

    public static final int SLOTS_PER_PAGE = 81;
    public static final String TAG_PAGES = LoliPickaxeLevels.TAG_PAGES;
    public static final String TAG_PAGE_LIST = "PageList";
    public static final String TAG_ITEMS = "Items";
    public static final String TAG_CUR_PAGE = "CurPage";
    /** 原版 ItemStack 的 Count 是 byte，超过 127 会回绕；用独立字符串保存大数量。 */
    public static final String TAG_COUNT = "LoliCount";
    public static final String TAG_COUNT_BIG = "LoliCountBig";
    /** 单格理论容量：约 1e100，显示时使用科学记数法。 */
    public static final BigInteger MAX_COUNT = BigInteger.TEN.pow(1000);
    /** 「无限页」的逻辑页码上限；页数据按需惰性创建，不会预先分配。 */
    public static final int LOGICAL_UNLIMITED = Integer.MAX_VALUE / 4;

    /**
     * 服务端硬上限：任何来源的页码（NBT 里的 CurPage、客户端包里的 page/delta）都必须落在
     * [0, MAX_PAGE]。saveVirtual 会按 page 补齐 PageList，不钳制的话客户端只要发一个
     * SetPagePacket(2^31-1) 再放一件物品，服务端就会尝试分配上亿个 CompoundTag 直接 OOM。
     */
    public static final int MAX_PAGE = 4096;

    /** 把任意来源（NBT / 客户端包）的页码钳到安全区间；负数一律视为第 0 页。 */
    /**
     * 储物室数据（页 / 当前页 / 特殊格布局）现在存在文件仓库里，物品上只保留编号。
     * 旧存档的页数据会在首次访问时自动迁移到文件。
     */
    private static CompoundTag store(ItemStack pickaxe) {
        // 同一把镐子的连续访问复用同一份数据：load() 会读物品标签（1.21 还要整份 copy），
        // 逐格逐 tick 调用会非常慢。
        // 缓存必须按编号校验：物品刚拿到编号（或编号被改）时不能继续用旧的空数据。
        String id = LoliStoreRepository.idOf(pickaxe);
        if (pickaxe == cachedStoreStack && cachedStoreData != null
                && java.util.Objects.equals(id, cachedStoreId)) {
            return cachedStoreData;
        }
        CompoundTag data = LoliStoreRepository.load(pickaxe, null);
        cachedStoreStack = pickaxe;
        cachedStoreData = data;
        cachedStoreId = id;
        return data;
    }

    private static ItemStack cachedStoreStack;
    private static CompoundTag cachedStoreData;
    private static String cachedStoreId;

    public static int clampPage(int page) {
        if (page <= 0) return 0;
        return Math.min(page, MAX_PAGE);
    }

    private PagedPickaxeStorage() {}

    /** 该页该格是否被特殊条目（液体/气体/热量/能量）保留。 */
    public static boolean isSpecialSlot(ItemStack pickaxe, int page, int slot) {
        if (pickaxe == null) return false;
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(pickaxe);
        if (tag == null) return false;
        ListTag layout = tag.getList("LoliSpecialLayout", 10);
        for (int i = 0; i < layout.size(); i++) {
            CompoundTag e = layout.getCompound(i);
            if (e.getInt("Page") == page && e.getInt("Slot") == slot) return true;
        }
        return false;
    }

    /**
     * 一次性把「特殊条目占位」展开成 Set，供 insert 的三层循环查询。
     * 原来的 isSpecialSlot 每次都要重新取一遍 ListTag，在「掉落物 × 页 × 81 格」里会重复几十万次；
     * 没有占位时返回空集合，查询零分配。
     */
    private static java.util.Set<Long> specialSlotKeys(ItemStack pickaxe) {
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(pickaxe);
        if (tag == null) return java.util.Set.of();
        ListTag layout = tag.getList("LoliSpecialLayout", 10);
        if (layout.isEmpty()) return java.util.Set.of();
        java.util.Set<Long> keys = new java.util.HashSet<>(Math.max(4, layout.size() * 2));
        for (int i = 0; i < layout.size(); i++) {
            CompoundTag e = layout.getCompound(i);
            keys.add(slotKey(e.getInt("Page"), e.getInt("Slot")));
        }
        return keys;
    }

    private static long slotKey(int page, int slot) {
        return ((long) page << 32) | (slot & 0xFFFFFFFFL);
    }

    /** 是否按需无限开新页：氪金萝莉，或「储存室升级 + 阶乘集合」的普通萝莉。 */
    public static boolean unlimitedPages(ItemStack pickaxe) {
        if (isLoliPickaxe(pickaxe)) return true;
        return LoliPickaxeLevels.get(pickaxe, UpgradeType.NETHER_STAR) > 0
                && com.anotherstar.lolipickaxe.core.Factorial.level(pickaxe) > 0;
    }

    public static CompoundTag pages(ItemStack pickaxe) {
        return com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(pickaxe).getCompound(TAG_PAGES);
    }

    /** 读取大数量；兼容旧的 int/byte 数据。 */
    public static BigInteger readCount(CompoundTag entry) {
        if (entry.contains(TAG_COUNT_BIG)) {
            try {
                BigInteger value = new BigInteger(entry.getString(TAG_COUNT_BIG));
                return value.signum() < 0 ? BigInteger.ZERO : value.min(MAX_COUNT);
            } catch (NumberFormatException ignored) {
                return BigInteger.ZERO;
            }
        }
        if (entry.contains(TAG_COUNT)) {
            return BigInteger.valueOf(Math.max(0, entry.getInt(TAG_COUNT)));
        }
        return BigInteger.valueOf(Math.max(0, entry.getByte("Count") & 0xFF));
    }

    /** 只取物品原型（Count=1），数量由 readCount 单独读取。 */
    public static ItemStack readPrototype(CompoundTag entry) {
        CompoundTag copy = entry.copy();
        copy.putByte("Count", (byte) 1);
        ItemStack stack = ItemStack.parseOptional(com.anotherstar.lolipickaxe.api.Registries121.VANILLA, copy);
        if (!stack.isEmpty()) stack.setCount(1);
        return stack;
    }

    public static CompoundTag saveVirtualEntry(ItemStack prototype, BigInteger count) {
        ItemStack one = prototype.copy();
        one.setCount(1);
        CompoundTag entry = (CompoundTag) one.save(com.anotherstar.lolipickaxe.api.Registries121.VANILLA, new CompoundTag());
        entry.putString(TAG_COUNT_BIG, count.toString());
        return entry;
    }

    public static void loadVirtual(ItemStack pickaxe, int page, LoliStorageContainer container) {
        container.clearContent();
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(pickaxe);
        if (tag == null || !tag.contains(TAG_PAGES)) return;
        if (page < 0 || page > MAX_PAGE) return;
        ListTag list = tag.getCompound(TAG_PAGES).getList(TAG_PAGE_LIST, 10);
        if (page >= list.size()) return;
        ListTag items = list.getCompound(page).getList(TAG_ITEMS, 10);
        for (int i = 0; i < items.size(); i++) {
            CompoundTag entry = items.getCompound(i);
            int slot = entry.getByte("Slot") & 255;
            if (slot >= SLOTS_PER_PAGE) continue;
            ItemStack prototype = readPrototype(entry);
            BigInteger count = readCount(entry);
            if (!prototype.isEmpty() && count.signum() > 0) container.setRaw(slot, prototype, count);
        }
    }

    public static void saveVirtual(ItemStack pickaxe, int page, LoliStorageContainer container) {
        // 页码先做服务端钳制：超界页既不写数据也不补齐 PageList（否则会被伪造页码撑爆内存）。
        if (page < 0 || page > MAX_PAGE) return;
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(pickaxe);
        CompoundTag pages = tag.getCompound(TAG_PAGES);
        ListTag list = pages.getList(TAG_PAGE_LIST, 10);
        ListTag items = new ListTag();
        for (int i = 0; i < SLOTS_PER_PAGE; i++) {
            ItemStack prototype = container.prototype(i);
            BigInteger count = container.count(i);
            if (prototype.isEmpty() || count.signum() <= 0) continue;
            CompoundTag entry = saveVirtualEntry(prototype, count);
            entry.putByte("Slot", (byte) i);
            items.add(entry);
        }
        // 空的、尚未存在的页不创建数据（惰性），只记录当前页码。
        if (items.isEmpty() && page >= list.size()) {
            pages.putInt(TAG_CUR_PAGE, page);
            tag.put(TAG_PAGES, pages);
        LoliStoreRepository.flush(pickaxe);
            com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(pickaxe, tag);
            return;
        }
        while (list.size() <= page) list.add(new CompoundTag());
        CompoundTag pageTag = list.getCompound(page);
        pageTag.put(TAG_ITEMS, items);
        list.set(page, pageTag);
        pages.put(TAG_PAGE_LIST, list);
        pages.putInt(TAG_CUR_PAGE, page);
        tag.put(TAG_PAGES, pages);
        LoliStoreRepository.flush(pickaxe);
        // editableTag 是副本，必须写回，否则整页储物数据不会落盘。
        com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(pickaxe, tag);
    }

    /** 氪金萝莉：无限开新页，因此永远比已存在的页多一页。 */
    public static boolean isLoliPickaxe(ItemStack pickaxe) {
        return pickaxe.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
    }

    private static int existingPageCount(ItemStack pickaxe) {
        var tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(pickaxe);
        if (tag == null || !tag.contains(TAG_PAGES)) return 1;
        var list = tag.getCompound(TAG_PAGES).getList(TAG_PAGE_LIST, 10);
        return Math.max(1, list.size());
    }

    /** 当前可翻页数量：普通萝莉由 LoliBackpackPage 决定；氪金/阶乘集合按需无限开页。 */
    public static int pageCount(ItemStack pickaxe) {
        if (isLoliPickaxe(pickaxe)) return existingPageCount(pickaxe) + 1;
        // 阶乘集合：仅在已安装储存室升级（下界之星）时才把逻辑页数视为无限。
        int star = LoliPickaxeLevels.get(pickaxe, UpgradeType.NETHER_STAR);
        if (star > 0 && com.anotherstar.lolipickaxe.core.Factorial.level(pickaxe) > 0) {
            return LOGICAL_UNLIMITED;
        }
        // 原版 getTransformValue：LoliBackpackPage = 2 << lv，即 2/4/8/16/32 页。
        return star <= 0 ? 2 : Math.max(2, LoliValues.backpackPage(star));
    }

    public static int curPage(ItemStack pickaxe) {
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(pickaxe);
        if (tag == null || !tag.contains(TAG_PAGES)) return 0;
        return clampPage(tag.getCompound(TAG_PAGES).getInt(TAG_CUR_PAGE));
    }

    public static void setCurPage(ItemStack pickaxe, int page) {
        CompoundTag pages = store(pickaxe).getCompound(TAG_PAGES);
        pages.putInt(TAG_CUR_PAGE, clampPage(page));
        store(pickaxe).put(TAG_PAGES, pages);
        LoliStoreRepository.flush(pickaxe);
    }

    /**
     * 从任意已存在的页中取出最多 max 个物品；用于链接方块输出。
     * 直接改 NBT 条目，不再「载入整页 → 改 → 整页重写」，避免每个 tick 都全量序列化。
     */
    public static ItemStack extractAny(ItemStack pickaxe, int max) {
        if (max <= 0 || pickaxe == null || pickaxe.isEmpty()) return ItemStack.EMPTY;
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(pickaxe);
        if (tag == null || !tag.contains(TAG_PAGES)) return ItemStack.EMPTY;
        CompoundTag pages = tag.getCompound(TAG_PAGES);
        ListTag list = pages.getList(TAG_PAGE_LIST, 10);
        int pagesLimit = Math.min(list.size(), MAX_PAGE);
        for (int p = 0; p < pagesLimit; p++) {
            CompoundTag pageTag = list.getCompound(p);
            ListTag items = pageTag.getList(TAG_ITEMS, 10);
            for (int i = 0; i < items.size(); i++) {
                CompoundTag entry = items.getCompound(i);
                ItemStack proto = readPrototype(entry);
                BigInteger count = readCount(entry);
                if (proto.isEmpty() || count.signum() <= 0) continue;
                int take = count.min(BigInteger.valueOf(max)).intValue();
                if (take <= 0) continue;
                BigInteger left = count.subtract(BigInteger.valueOf(take));
                if (left.signum() <= 0) {
                    // 取空就删条目，避免留下 0 数量的幽灵格。
                    items.remove(i);
                } else {
                    entry.putString(TAG_COUNT_BIG, left.toString());
                    entry.remove(TAG_COUNT);
                }
                pageTag.put(TAG_ITEMS, items);
                list.set(p, pageTag);
                pages.put(TAG_PAGE_LIST, list);
                tag.put(TAG_PAGES, pages);
        LoliStoreRepository.flush(pickaxe);
                // editableTag 是副本：取出后必须写回，否则数量不会减少（等于无限复制）。
                com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(pickaxe, tag);
                ItemStack out = proto.copy();
                out.setCount(take);
                return out;
            }
        }
        return ItemStack.EMPTY;
    }

    /** 自动收纳：真实数量用 BigInteger 叠放；氪金萝莉会自动开新页。 */
    public static java.util.List<ItemStack> insert(ItemStack pickaxe, java.util.List<ItemStack> drops) {
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(pickaxe);
        CompoundTag pages = tag.getCompound(TAG_PAGES);
        ListTag list = pages.getList(TAG_PAGE_LIST, 10);
        boolean unlimited = unlimitedPages(pickaxe);
        // 特殊条目占位只展开一次，后面的三层循环直接查集合，不再逐格读 NBT。
        java.util.Set<Long> specialSlots = specialSlotKeys(pickaxe);
        int pageCount;
        if (unlimited) {
            // 惰性：只加载已存在的页，新页在真正需要时再追加，避免上亿空页占内存。
            // 同时受 MAX_PAGE 保护：被改坏的 NBT 里塞了上百万页也不会一次性全读进内存。
            pageCount = Math.min(Math.max(1, list.size()), MAX_PAGE);
        } else {
            pageCount = Math.min(pageCount(pickaxe), MAX_PAGE);
            while (list.size() < pageCount) list.add(new CompoundTag());
        }
        // 记录真正改动过的页；收尾时只重新序列化这些页，没动过的页原样留在 NBT 里，避免整包重写。
        java.util.BitSet dirtyPages = new java.util.BitSet();

        java.util.List<ItemStack[]> protos = new java.util.ArrayList<>(pageCount);
        java.util.List<BigInteger[]> counts = new java.util.ArrayList<>(pageCount);
        for (int p = 0; p < pageCount; p++) {
            ItemStack[] slotProtos = new ItemStack[SLOTS_PER_PAGE];
            java.util.Arrays.fill(slotProtos, ItemStack.EMPTY);
            BigInteger[] slotCounts = new BigInteger[SLOTS_PER_PAGE];
            java.util.Arrays.fill(slotCounts, BigInteger.ZERO);
            ListTag items = list.getCompound(p).getList(TAG_ITEMS, 10);
            for (int i = 0; i < items.size(); i++) {
                CompoundTag entry = items.getCompound(i);
                int slot = entry.getByte("Slot") & 255;
                if (slot >= SLOTS_PER_PAGE) continue;
                ItemStack proto = readPrototype(entry);
                BigInteger count = readCount(entry);
                if (!proto.isEmpty() && count.signum() > 0) {
                    slotProtos[slot] = proto;
                    slotCounts[slot] = count.min(MAX_COUNT);
                }
            }
            protos.add(slotProtos);
            counts.add(slotCounts);
        }

        java.util.List<ItemStack> remaining = new java.util.ArrayList<>();
        for (ItemStack drop : drops) {
            if (drop.isEmpty()) continue;
            BigInteger left = BigInteger.valueOf(drop.getCount());
            ItemStack proto = drop.copy();
            proto.setCount(1);

            // 先并入同类物品。
            for (int p = 0; p < protos.size() && left.signum() > 0; p++) {
                ItemStack[] slotProtos = protos.get(p);
                BigInteger[] slotCounts = counts.get(p);
                for (int i = 0; i < SLOTS_PER_PAGE && left.signum() > 0; i++) {
                    if (specialSlots.contains(slotKey(p, i))) continue;
                    if (slotProtos[i].isEmpty() || !ItemStack.isSameItemSameComponents(slotProtos[i], proto)) continue;
                    BigInteger space = MAX_COUNT.subtract(slotCounts[i]);
                    if (space.signum() <= 0) continue;
                    BigInteger move = left.min(space);
                    slotCounts[i] = slotCounts[i].add(move);
                    left = left.subtract(move);
                    dirtyPages.set(p);
                }
            }

            // 再占用空格。
            for (int p = 0; p < protos.size() && left.signum() > 0; p++) {
                ItemStack[] slotProtos = protos.get(p);
                BigInteger[] slotCounts = counts.get(p);
                for (int i = 0; i < SLOTS_PER_PAGE && left.signum() > 0; i++) {
                    if (specialSlots.contains(slotKey(p, i))) continue;
                    if (!slotProtos[i].isEmpty()) continue;
                    BigInteger move = left.min(MAX_COUNT);
                    slotProtos[i] = proto.copy();
                    slotCounts[i] = move;
                    left = left.subtract(move);
                    dirtyPages.set(p);
                }
            }

            // 无限页：放不下就按需开新页（阶乘集合 / 氪金萝莉）；页数受 MAX_PAGE 硬上限保护。
            while (left.signum() > 0 && unlimited && protos.size() < MAX_PAGE) {
                int newPage = protos.size();
                ItemStack[] slotProtos = new ItemStack[SLOTS_PER_PAGE];
                java.util.Arrays.fill(slotProtos, ItemStack.EMPTY);
                BigInteger[] slotCounts = new BigInteger[SLOTS_PER_PAGE];
                java.util.Arrays.fill(slotCounts, BigInteger.ZERO);
                for (int i = 0; i < SLOTS_PER_PAGE && left.signum() > 0; i++) {
                    if (specialSlots.contains(slotKey(newPage, i))) continue;
                    BigInteger move = left.min(MAX_COUNT);
                    slotProtos[i] = proto.copy();
                    slotCounts[i] = move;
                    left = left.subtract(move);
                }
                protos.add(slotProtos);
                counts.add(slotCounts);
                dirtyPages.set(newPage);
            }

            if (left.signum() > 0) {
                ItemStack rest = drop.copy();
                rest.setCount(left.min(BigInteger.valueOf(Integer.MAX_VALUE)).intValue());
                remaining.add(rest);
            }
        }

        pageCount = protos.size();
        while (list.size() < pageCount) list.add(new CompoundTag());
        for (int p = 0; p < pageCount; p++) {
            // 没被改动过的页跳过重写：旧实现每次收纳都会把所有页重新序列化一遍。
            if (!dirtyPages.get(p)) continue;
            ListTag items = new ListTag();
            ItemStack[] slotProtos = protos.get(p);
            BigInteger[] slotCounts = counts.get(p);
            for (int i = 0; i < SLOTS_PER_PAGE; i++) {
                if (slotProtos[i].isEmpty() || slotCounts[i].signum() <= 0) continue;
                CompoundTag entry = saveVirtualEntry(slotProtos[i], slotCounts[i]);
                entry.putByte("Slot", (byte) i);
                items.add(entry);
            }
            CompoundTag pageTag = list.getCompound(p);
            pageTag.put(TAG_ITEMS, items);
            list.set(p, pageTag);
        }
        pages.put(TAG_PAGE_LIST, list);
        tag.put(TAG_PAGES, pages);
        LoliStoreRepository.flush(pickaxe);
        // editableTag 是副本，必须写回，否则自动收纳的物品不会真正存进萝莉。
        com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(pickaxe, tag);
        return remaining;
    }
}
