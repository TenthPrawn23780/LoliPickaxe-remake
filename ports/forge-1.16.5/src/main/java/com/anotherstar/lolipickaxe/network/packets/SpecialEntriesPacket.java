package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.storage.StorageSpecial;
import net.minecraft.network.PacketBuffer;

import java.util.function.Supplier;
import com.anotherstar.lolipickaxe.api.ClientPacketHandlers;

/** 服务端 -> 客户端：储物室特殊条目（液体/气体/热量/能量）及其占用格。 */
public final class SpecialEntriesPacket {

    /** 热量等数量字符串可能长达 1001 位（10^1000），上限必须大于它，否则会被截断成错误值。 */
    private static final int COUNT_UTF = 20000;

    private int containerId;
    private StorageSpecial[] entries = new StorageSpecial[0];

    public SpecialEntriesPacket() {}

    public SpecialEntriesPacket(int containerId, StorageSpecial[] entries) {
        this.containerId = containerId;
        this.entries = entries;
    }

    public SpecialEntriesPacket(PacketBuffer buf) {
        this.containerId = buf.readVarInt();
        int size = Math.max(0, Math.min(buf.readVarInt(), 81));
        this.entries = new StorageSpecial[size];
        for (int i = 0; i < size; i++) {
            entries[i] = new StorageSpecial(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readString(256), buf.readString(256), buf.readString(COUNT_UTF));
        }
    }

    public void encode(PacketBuffer buf) {
        buf.writeVarInt(containerId);
        int size = Math.min(entries.length, 81);
        buf.writeVarInt(size);
        for (int i = 0; i < size; i++) {
            StorageSpecial e = entries[i];
            buf.writeVarInt(e.kind());
            buf.writeVarInt(e.slot());
            buf.writeVarInt(e.page());
            buf.writeVarInt(e.fluidIndex());
            buf.writeString(e.id(), 256);
            buf.writeString(e.name(), 256);
            buf.writeString(e.amount(), COUNT_UTF);
        }
    }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        try {
            if (!ctx.serverSide()) {
                ctx.enqueueWork(() -> {
                    ClientPacketHandlers h = com.anotherstar.lolipickaxe.api.ClientHandlersHolder.get();
                    h.setSpecialEntries(containerId, entries);
                });
            }
        } finally {
            ctx.setHandled();
        }
    }
}
