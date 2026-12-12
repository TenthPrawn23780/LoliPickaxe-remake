package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import java.util.function.Supplier;
import com.anotherstar.lolipickaxe.api.ClientPacketHandlers;

public final class StorageCountsPacket {

    /** BigInteger 数量字符串最长约 1001 位（MAX_COUNT = 10^1000），上限必须大于它，否则数字会被截断成错误值。 */
    private static final int COUNT_UTF = 1200;
    private int containerId;
    private int page;
    private String[] counts = new String[0];

    public StorageCountsPacket() {}
    public StorageCountsPacket(int containerId, int page, String[] counts) {
        this.containerId = containerId;
        this.page = page;
        this.counts = counts;
    }
    public StorageCountsPacket(PacketBuffer buf) {
        this.containerId = buf.readVarInt();
        this.page = buf.readVarInt();
        int size = Math.max(0, Math.min(buf.readVarInt(), 81));
        this.counts = new String[size];
        for (int i = 0; i < size; i++) this.counts[i] = buf.readString(COUNT_UTF);
    }
    public void encode(PacketBuffer buf) {
        buf.writeVarInt(containerId);
        buf.writeVarInt(page);
        int size = Math.min(counts.length, 81);
        buf.writeVarInt(size);
        for (int i = 0; i < size; i++) buf.writeString(counts[i], COUNT_UTF);
    }
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        try {
            if (!ctx.serverSide()) {
                ctx.enqueueWork(() -> {
                    ClientPacketHandlers h = com.anotherstar.lolipickaxe.api.ClientHandlersHolder.get();
                    h.setStorageCounts(containerId, counts);
                });
            }
        } finally {
            ctx.setHandled();
        }
    }
}
