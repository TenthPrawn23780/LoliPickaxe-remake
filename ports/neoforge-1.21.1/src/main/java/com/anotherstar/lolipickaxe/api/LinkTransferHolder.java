package com.anotherstar.lolipickaxe.api;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.Direction;

/** 未注入时所有传输都是空操作（链接方块不崩，只是不搬运外部容器）。 */
public final class LinkTransferHolder {

    private static volatile LinkTransferBridge instance;

    private LinkTransferHolder() {}

    public static void install(LinkTransferBridge bridge) { instance = bridge; }

    public static LinkTransferBridge get() { LinkTransferBridge current = instance; return current != null ? current : NOOP; }

    public static final LinkTransferBridge NOOP = new LinkTransferBridge() {
        @Override public ItemStack extractItems(BlockEntity n, Direction s, int c) { return ItemStack.EMPTY; }
        @Override public ItemStack insertItem(BlockEntity n, Direction s, ItemStack stack) { return stack; }
        @Override public long extractFluid(BlockEntity n, Direction s, String f, int c) { return 0L; }
        @Override public String[] extractAnyFluid(BlockEntity n, Direction s, int c) { return null; }
        @Override public int insertFluid(BlockEntity n, Direction s, String f, int a) { return 0; }
        @Override public boolean receiveEnergy(BlockEntity n, Direction s, int a) { return false; }
    };
}
