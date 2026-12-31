package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.storage.StorageSpecial;
import net.minecraft.network.PacketBuffer;

import java.util.function.Supplier;
import com.anotherstar.lolipickaxe.api.ClientPacketHandlers;

/** 特殊条目增量：只发新增/变化条目和要移除的 serial。 */
public final class SpecialDeltaPacket {

    /** 热量等数量字符串可能长达 1001 位（10^1000），上限必须大于它，否则会被截断成错误值。 */
    private static final int COUNT_UTF = 25000;

    private int containerId;
    private int[] removed = new int[0];
    private StorageSpecial[] changed = new StorageSpecial[0];

    public SpecialDeltaPacket() {}

    public SpecialDeltaPacket(int containerId, int[] removed, StorageSpecial[] changed) {
        this.containerId = containerId;
        this.removed = removed;
        this.changed = changed;
    }

    public SpecialDeltaPacket(PacketBuffer buf) {
        this.containerId = buf.readVarInt();
        int r = Math.max(0, Math.min(buf.readVarInt(), 81));
        this.removed = new int[r];
        for (int i = 0; i < r; i++) removed[i] = buf.readVarInt();
        int c = Math.max(0, Math.min(buf.readVarInt(), 81));
        this.changed = new StorageSpecial[c];
        for (int i = 0; i < c; i++) {
            changed[i] = new StorageSpecial(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readString(256), buf.readString(256), buf.readString(COUNT_UTF));
        }
    }

    public void encode(PacketBuffer buf) {
        buf.writeVarInt(containerId);
        buf.writeVarInt(removed.length);
        for (int serial : removed) buf.writeVarInt(serial);
        buf.writeVarInt(changed.length);
        for (StorageSpecial e : changed) {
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
                    h.setSpecialDelta(containerId, removed, changed);
                });
            }
        } finally {
            ctx.setHandled();
        }
    }
}
