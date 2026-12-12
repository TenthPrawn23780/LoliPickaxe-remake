package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;

import java.util.function.Supplier;
import com.anotherstar.lolipickaxe.api.ClientPacketHandlers;

/** 服务端 -> 客户端：同步储物室液体格（注册名 + BigInteger 字符串数量）。 */
public final class FluidCountsPacket {

    /** BigInteger 数量字符串最长约 1001 位（MAX_COUNT = 10^1000），上限必须大于它，否则数字会被截断成错误值。 */
    private static final int COUNT_UTF = 1200;

    private int containerId;
    private String[] ids = new String[0];
    private String[] amounts = new String[0];

    public FluidCountsPacket() {}

    public FluidCountsPacket(int containerId, String[] ids, String[] amounts) {
        this.containerId = containerId;
        this.ids = ids;
        this.amounts = amounts;
    }

    public FluidCountsPacket(PacketBuffer buf) {
        this.containerId = buf.readVarInt();
        int size = Math.max(0, Math.min(buf.readVarInt(), 9));
        this.ids = new String[size];
        this.amounts = new String[size];
        for (int i = 0; i < size; i++) {
            this.ids[i] = buf.readString(256);
            this.amounts[i] = buf.readString(COUNT_UTF);
        }
    }

    public void encode(PacketBuffer buf) {
        buf.writeVarInt(containerId);
        int size = Math.min(ids.length, 9);
        buf.writeVarInt(size);
        for (int i = 0; i < size; i++) {
            buf.writeString(ids[i], 256);
            buf.writeString(i < amounts.length ? amounts[i] : "0", COUNT_UTF);
        }
    }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        try {
            if (!ctx.serverSide()) {
                ctx.enqueueWork(() -> {
                    ClientPacketHandlers h = com.anotherstar.lolipickaxe.api.ClientHandlersHolder.get();
                    h.setFluidCounts(containerId, ids, amounts);
                });
            }
        } finally {
            ctx.setHandled();
        }
    }
}
