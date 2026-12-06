package com.anotherstar.lolipickaxe.storage;

/**
 * 储物室中与物品共用格子的特殊条目：液体、气体、热量、能量。
 *
 * <p>由 Java 16+ 的 record 降级为等价的 final 类：保留同名访问器、equals/hashCode/toString，
 * 调用点无需改动。</p>
 */
public final class StorageSpecial {

    public static final int FLUID = 0;
    public static final int GAS = 1;
    public static final int HEAT = 2;
    public static final int ENERGY = 3;

    private final int kind;
    private final int slot;
    private final int page;
    private final int fluidIndex;
    private final String id;
    private final String name;
    private final String amount;

    public StorageSpecial(int kind, int slot, int page, int fluidIndex,
                          String id, String name, String amount) {
        this.kind = kind;
        this.slot = slot;
        this.page = page;
        this.fluidIndex = fluidIndex;
        this.id = id;
        this.name = name;
        this.amount = amount;
    }

    public int kind() { return kind; }
    public int slot() { return slot; }
    public int page() { return page; }
    public int fluidIndex() { return fluidIndex; }
    public String id() { return id; }
    public String name() { return name; }
    public String amount() { return amount; }

    /** 稳定 serial（kind + id）；用于增量同步，不参与 NBT 持久化。 */
    public int serial() {
        return kind * 1_000_003 + (id == null ? 0 : id.hashCode());
    }

    /**
     * 条目是否落在合法范围内。
     * 服务端 buildSpecials 生成的和客户端从包里收到的都用同一套判定，
     * 避免越界 kind / 负页码 / 越界槽位被当成「特殊格」渲染出来（幽灵槽位）。
     */
    public boolean isValid() {
        return kind >= FLUID && kind <= ENERGY
                && slot >= 0 && slot < PagedPickaxeStorage.SLOTS_PER_PAGE
                && page >= 0 && page <= PagedPickaxeStorage.MAX_PAGE
                && id != null && name != null && amount != null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof StorageSpecial)) return false;
        StorageSpecial other = (StorageSpecial) o;
        return kind == other.kind && slot == other.slot && page == other.page
                && fluidIndex == other.fluidIndex
                && java.util.Objects.equals(id, other.id)
                && java.util.Objects.equals(name, other.name)
                && java.util.Objects.equals(amount, other.amount);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(kind, slot, page, fluidIndex, id, name, amount);
    }

    @Override
    public String toString() {
        return "StorageSpecial[kind=" + kind + ", slot=" + slot + ", page=" + page
                + ", fluidIndex=" + fluidIndex + ", id=" + id + ", name=" + name
                + ", amount=" + amount + "]";
    }
}
