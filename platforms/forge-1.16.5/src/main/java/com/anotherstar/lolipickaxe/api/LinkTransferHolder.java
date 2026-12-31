package com.anotherstar.lolipickaxe.api;

import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;

/** 未注入时所有传输都是空操作（链接方块不崩，只是不搬运外部容器）。 */
public final class LinkTransferHolder {

    private static volatile LinkTransferBridge instance;

    private LinkTransferHolder() {}

    public static void install(LinkTransferBridge bridge) { instance = bridge; }

    public static LinkTransferBridge get() { LinkTransferBridge current = instance; return current != null ? current : NOOP; }

    public static final LinkTransferBridge NOOP = new LinkTransferBridge() {
        @Override public ItemStack extractItems(TileEntity n, Direction s, int c) { return ItemStack.EMPTY; }
        @Override public ItemStack insertItem(TileEntity n, Direction s, ItemStack stack) { return stack; }
        @Override public long extractFluid(TileEntity n, Direction s, String f, int c) { return 0L; }
        @Override public String[] extractAnyFluid(TileEntity n, Direction s, int c) { return null; }
        @Override public int insertFluid(TileEntity n, Direction s, String f, int a) { return 0; }
        @Override public boolean receiveEnergy(TileEntity n, Direction s, int a) { return false; }
    };
}
