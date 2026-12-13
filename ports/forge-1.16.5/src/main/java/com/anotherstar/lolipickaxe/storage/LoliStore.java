package com.anotherstar.lolipickaxe.storage;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.ListNBT;

import java.math.BigInteger;

/**
 * 萝莉储物室的纯数据层（1.16.5 自己实现，只依赖 ItemStack / NBT）。
 *
 * <p>设计要点：</p>
 * <ul>
 *   <li>一格 = 一个「物品原型 + BigInteger 数量」。{@code ItemStack} 的 Count 是 byte，
 *       装不下真实数量，所以原型固定写成 1，真实数量单独存在 {@code N} 里。</li>
 *   <li>数据挂在萝莉镐自己的 NBT 下（{@code LoliStore}），跟界面/容器无关，
 *       所以界面怎么开关都不会影响数据。</li>
 *   <li>读写都做了兜底：任何损坏的 NBT 只会让对应格子变成空，不抛异常。</li>
 * </ul>
 */
public final class LoliStore {

    /** 每页格子数。 */
    public static final int SLOTS = 81;
    /** 每行格子数。 */
    public static final int COLS = 9;
    /** 页数上限。 */
    /** 硬上限，防止阶乘把页数算成天文数字后界面无法翻页。 */
    public static final int MAX_PAGE = 4096;

    private static final String TAG_ROOT = "LoliStore";
    private static final String TAG_PAGE = "Page";
    private static final String TAG_PAGES = "Pages";
    private static final String TAG_ITEMS = "Items";
    private static final String TAG_SLOT = "S";
    private static final String TAG_COUNT = "N";

    /** 一页的数据。 */
    public static final class Page {
        public final ItemStack[] items = new ItemStack[SLOTS];
        public final BigInteger[] counts = new BigInteger[SLOTS];

        public Page() {
            for (int i = 0; i < SLOTS; i++) {
                items[i] = ItemStack.EMPTY;
                counts[i] = BigInteger.ZERO;
            }
        }

        public boolean empty(int slot) {
            return slot < 0 || slot >= SLOTS
                    || items[slot].isEmpty() || counts[slot].signum() <= 0;
        }

        public void clear(int slot) {
            if (slot < 0 || slot >= SLOTS) return;
            items[slot] = ItemStack.EMPTY;
            counts[slot] = BigInteger.ZERO;
        }

        /** 这一页有没有东西（用于判断能否删页，目前只用于统计）。 */
        public boolean isEmpty() {
            for (int i = 0; i < SLOTS; i++) if (!empty(i)) return false;
            return true;
        }
    }

    private LoliStore() {}

    public static int clamp(int page) {
        return Math.max(0, Math.min(page, MAX_PAGE));
    }

    private static CompoundNBT root(ItemStack pickaxe) {
        CompoundNBT tag = pickaxe.getOrCreateTag();
        if (!tag.contains(TAG_ROOT, 10)) tag.put(TAG_ROOT, new CompoundNBT());
        return tag.getCompound(TAG_ROOT);
    }

    private static void save(ItemStack pickaxe, CompoundNBT root) {
        pickaxe.getOrCreateTag().put(TAG_ROOT, root);
    }

    public static int page(ItemStack pickaxe) {
        if (pickaxe == null || pickaxe.isEmpty()) return 0;
        return clamp(root(pickaxe).getInt(TAG_PAGE));
    }

    public static void setPage(ItemStack pickaxe, int page) {
        if (pickaxe == null || pickaxe.isEmpty()) return;
        CompoundNBT r = root(pickaxe);
        int max = allowedPages(pickaxe) - 1;
        r.putInt(TAG_PAGE, Math.max(0, Math.min(page, max)));
        save(pickaxe, r);
    }

    /**
     * 该镐子允许的页数：由「下界之星」升级决定（{@code Factorial.pages}），
     * 再叠加阶乘集合的增幅，最后钳到 {@link #MAX_PAGE}。
     */
    public static int allowedPages(ItemStack pickaxe) {
        double value;
        try {
            value = com.anotherstar.lolipickaxe.core.Factorial.pages(pickaxe);
        } catch (Throwable ignored) {
            value = 2.0D;
        }
        if (!(value >= 1.0D)) value = 1.0D;
        if (value > MAX_PAGE) value = MAX_PAGE;
        return (int) value;
    }

    /** 页数至少为 1。 */
    public static int pageCount(ItemStack pickaxe) {
        if (pickaxe == null || pickaxe.isEmpty()) return 1;
        return allowedPages(pickaxe);
    }

    public static Page readPage(ItemStack pickaxe, int page) {
        Page out = new Page();
        if (pickaxe == null || pickaxe.isEmpty()) return out;
        ListNBT pages = root(pickaxe).getList(TAG_PAGES, 10);
        if (page < 0 || page >= pages.size()) return out;
        return fromTag(pages.getCompound(page));
    }

    public static void writePage(ItemStack pickaxe, int page, Page data) {
        if (pickaxe == null || pickaxe.isEmpty() || data == null) return;
        int target = clamp(page);
        CompoundNBT r = root(pickaxe);
        ListNBT pages = r.getList(TAG_PAGES, 10);
        while (pages.size() <= target) pages.add(new CompoundNBT());
        pages.set(target, toTag(data));
        r.put(TAG_PAGES, pages);
        save(pickaxe, r);
    }

    /** 把一页序列化成 NBT（只写非空格子）。 */
    public static CompoundNBT toTag(Page data) {
        CompoundNBT out = new CompoundNBT();
        ListNBT items = new ListNBT();
        if (data != null) {
            for (int i = 0; i < SLOTS; i++) {
                if (data.empty(i)) continue;
                CompoundNBT entry = new CompoundNBT();
                data.items[i].write(entry);
                entry.putInt(TAG_SLOT, i);
                entry.putString(TAG_COUNT, data.counts[i].toString());
                items.add(entry);
            }
        }
        out.put(TAG_ITEMS, items);
        return out;
    }

    /** 从 NBT 还原一页；任何异常条目都跳过。 */
    public static Page fromTag(CompoundNBT tag) {
        Page out = new Page();
        if (tag == null) return out;
        ListNBT items = tag.getList(TAG_ITEMS, 10);
        for (int i = 0; i < items.size(); i++) {
            try {
                CompoundNBT entry = items.getCompound(i);
                int slot = entry.getInt(TAG_SLOT);
                if (slot < 0 || slot >= SLOTS) continue;
                ItemStack stack = ItemStack.read(entry);
                if (stack.isEmpty()) continue;
                BigInteger count = new BigInteger(entry.getString(TAG_COUNT));
                if (count.signum() <= 0) continue;
                stack.setCount(1);
                out.items[slot] = stack;
                out.counts[slot] = count;
            } catch (RuntimeException ignored) {
                // 单条损坏不影响其它格子。
            }
        }
        return out;
    }

    /** 同一物品（物品 + NBT 全等）。 */
    public static boolean same(ItemStack a, ItemStack b) {
        if (a.isEmpty() || b.isEmpty()) return false;
        return ItemStack.areItemsEqual(a, b) && ItemStack.areItemStackTagsEqual(a, b);
    }

    /**
     * 单格堆叠上限：只由「阶乘集合」决定（{@code Factorial.stackLimit}）。
     * 超过上限的部分会占用下一格，而不是被截断丢弃。
     */
    public static BigInteger stackLimit(ItemStack pickaxe) {
        double value;
        try {
            value = com.anotherstar.lolipickaxe.core.Factorial.stackLimit(pickaxe);
        } catch (Throwable ignored) {
            value = 64.0D;
        }
        if (!(value > 0.0D)) return BigInteger.valueOf(64L);
        java.math.BigDecimal decimal;
        try {
            decimal = java.math.BigDecimal.valueOf(value);
        } catch (Throwable ignored) {
            return BigInteger.valueOf(64L);
        }
        BigInteger limit = decimal.toBigInteger();
        if (limit.signum() <= 0) return BigInteger.valueOf(64L);
        // 与阶乘数值本身的绝对上限保持一致（1e1000）。
        BigInteger cap = BigInteger.TEN.pow(1000);
        return limit.compareTo(cap) > 0 ? cap : limit;
    }

    /**
     * 把 stack 存进一页，返回没能存下的剩余数量。
     *
     * <p>同一物品会并入未满的格子；每格上限是 {@code limit}（阶乘集合决定）。
     * 数量用 BigInteger 存字符串，不存在 byte 溢出，所以超过 127 不会回弹。</p>
     */
    public static int store(Page data, ItemStack stack, BigInteger limit) {
        if (data == null || stack.isEmpty()) return 0;
        if (limit == null || limit.signum() <= 0) limit = BigInteger.valueOf(64L);
        int remaining = stack.getCount();
        ItemStack proto = stack.copy();
        proto.setCount(1);

        // 先并入未满的同类格。
        for (int i = 0; i < SLOTS && remaining > 0; i++) {
            if (data.empty(i)) continue;
            if (!same(data.items[i], stack)) continue;
            BigInteger space = limit.subtract(data.counts[i]);
            if (space.signum() <= 0) continue;
            int add = space.min(BigInteger.valueOf(remaining)).intValue();
            data.counts[i] = data.counts[i].add(BigInteger.valueOf(add));
            remaining -= add;
        }
        // 再占用空格，每格最多 limit。
        for (int i = 0; i < SLOTS && remaining > 0; i++) {
            if (!data.empty(i)) continue;
            int add = limit.min(BigInteger.valueOf(remaining)).intValue();
            data.items[i] = proto.copy();
            data.counts[i] = BigInteger.valueOf(add);
            remaining -= add;
        }
        return remaining;
    }
}
