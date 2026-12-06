package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import net.minecraft.network.FriendlyByteBuf;

import java.util.function.Supplier;

/** 只同步发生变化的储物格数量（BigInteger 字符串）。 */
public final class StorageDeltaPacket implements CustomPacketPayload {

    /** 包 id：StorageDeltaPacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<StorageDeltaPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p13"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, StorageDeltaPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), StorageDeltaPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static StorageDeltaPacket decode(RegistryFriendlyByteBuf buf) { return new StorageDeltaPacket(buf); }


    /** BigInteger 数量字符串最长约 1001 位（MAX_COUNT = 10^1000），上限必须大于它，否则数字会被截断成错误值。 */
    private static final int COUNT_UTF = 1200;

    private int containerId;
    private int[] slots = new int[0];
    private String[] counts = new String[0];

    public StorageDeltaPacket() {}

    public StorageDeltaPacket(int containerId, int[] slots, String[] counts) {
        this.containerId = containerId;
        this.slots = slots;
        this.counts = counts;
    }

    public StorageDeltaPacket(FriendlyByteBuf buf) {
        this.containerId = buf.readVarInt();
        int size = Math.max(0, Math.min(buf.readVarInt(), 81));
        this.slots = new int[size];
        this.counts = new String[size];
        for (int i = 0; i < size; i++) {
            slots[i] = buf.readVarInt();
            counts[i] = buf.readUtf(COUNT_UTF);
        }
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(containerId);
        int size = Math.min(slots.length, 81);
        buf.writeVarInt(size);
        for (int i = 0; i < size; i++) {
            buf.writeVarInt(slots[i]);
            buf.writeUtf(i < counts.length ? counts[i] : "0", COUNT_UTF);
        }
    }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        try {
            if (!ctx.serverSide()) {
                ctx.enqueueWork(() -> {
                    var h = com.anotherstar.lolipickaxe.api.ClientHandlersHolder.get();
                    h.applyCountDelta(containerId, slots, counts);
                });
            }
        } finally {
            ctx.setHandled();
        }
    }
}
