package com.anotherstar.lolipickaxe.link;

import net.minecraft.nbt.CompoundTag;

/**
 * 一个面的配置：资源类型 × 方向。
 * 当前 UI 一次显示一个 activeType，但数据层已经按类型分开存，后续可同时配置多种资源。
 */
public final class LinkSideConfig {

    public static final int TYPE_ITEM = 0;
    public static final int TYPE_LIQUID = 1;
    public static final int TYPE_GAS = 2;
    public static final int TYPE_ENERGY = 3;
    public static final int TYPE_HEAT = 4;
    public static final int TYPE_COUNT = 5;

    public static final int NONE = 0;
    public static final int INPUT = 1;
    public static final int OUTPUT = 2;

    private int activeType = TYPE_ITEM;
    private final byte[] modes = new byte[TYPE_COUNT];

    public int activeType() { return activeType; }

    public void setActiveType(int type) {
        activeType = Math.max(0, Math.min(TYPE_COUNT - 1, type));
    }

    public int mode(int type) {
        return type >= 0 && type < TYPE_COUNT ? modes[type] : NONE;
    }

    public int activeMode() { return mode(activeType); }

    public void setMode(int type, int mode) {
        if (type < 0 || type >= TYPE_COUNT) return;
        modes[type] = (byte) Math.max(NONE, Math.min(OUTPUT, mode));
    }

    public void setActiveMode(int mode) { setMode(activeType, mode); }

    public void write(CompoundTag tag) {
        tag.putInt("Type", activeType);
        tag.putByteArray("Modes", modes);
    }

    public void read(CompoundTag tag) {
        setActiveType(tag.getInt("Type"));
        byte[] loaded = tag.getByteArray("Modes");
        for (int i = 0; i < Math.min(modes.length, loaded.length); i++) {
            modes[i] = (byte) Math.max(NONE, Math.min(OUTPUT, loaded[i]));
        }
    }
}
