package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import com.anotherstar.lolipickaxe.storage.StorageSpecial;
import net.minecraft.network.FriendlyByteBuf;

import java.util.function.Supplier;

/** 特殊条目增量：只发新增/变化条目和要移除的 serial。 */
public final class SpecialDeltaPacket implements CustomPacketPayload {

    /** 包 id：SpecialDeltaPacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<SpecialDeltaPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p14"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, SpecialDeltaPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), SpecialDeltaPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static SpecialDeltaPacket decode(RegistryFriendlyByteBuf buf) { return new SpecialDeltaPacket(buf); }


    /** 热量等数量字符串可能长达 1001 位（10^1000），上限必须大于它，否则会被截断成错误值。 */
    private static final int COUNT_UTF = 20000;

    private int containerId;
    private int[] removed = new int[0];
    private StorageSpecial[] changed = new StorageSpecial[0];

    public SpecialDeltaPacket() {}

    public SpecialDeltaPacket(int containerId, int[] removed, StorageSpecial[] changed) {
        this.containerId = containerId;
        this.removed = removed;
        this.changed = changed;
    }

    public SpecialDeltaPacket(FriendlyByteBuf buf) {
        this.containerId = buf.readVarInt();
        int r = Math.max(0, Math.min(buf.readVarInt(), 81));
        this.removed = new int[r];
        for (int i = 0; i < r; i++) removed[i] = buf.readVarInt();
        int c = Math.max(0, Math.min(buf.readVarInt(), 81));
        this.changed = new StorageSpecial[c];
        for (int i = 0; i < c; i++) {
            changed[i] = new StorageSpecial(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readUtf(256), buf.readUtf(256), buf.readUtf(COUNT_UTF));
        }
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(containerId);
        buf.writeVarInt(removed.length);
        for (int serial : removed) buf.writeVarInt(serial);
        buf.writeVarInt(changed.length);
        for (StorageSpecial e : changed) {
            buf.writeVarInt(e.kind());
            buf.writeVarInt(e.slot());
            buf.writeVarInt(e.page());
            buf.writeVarInt(e.fluidIndex());
            buf.writeUtf(e.id(), 256);
            buf.writeUtf(e.name(), 256);
            buf.writeUtf(e.amount(), COUNT_UTF);
        }
    }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        try {
            if (!ctx.serverSide()) {
                ctx.enqueueWork(() -> {
                    var h = com.anotherstar.lolipickaxe.api.ClientHandlersHolder.get();
                    h.setSpecialDelta(containerId, removed, changed);
                });
            }
        } finally {
            ctx.setHandled();
        }
    }
}
