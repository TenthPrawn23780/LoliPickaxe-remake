package com.anotherstar.lolipickaxe.storage;

/** 储物室中与物品共用格子的特殊条目：液体、气体、热量、能量。 */
public record StorageSpecial(int kind, int slot, int page, int fluidIndex,
                             String id, String name, String amount) {
    public static final int FLUID = 0;
    public static final int GAS = 1;
    public static final int HEAT = 2;
    public static final int ENERGY = 3;

    /** 稳定 serial（kind + id）；用于增量同步，不参与 NBT 持久化。 */
    public int serial() {
        return kind * 1_000_003 + (id == null ? 0 : id.hashCode());
    }
}
