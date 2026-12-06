package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import net.minecraft.network.FriendlyByteBuf;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import java.util.function.Supplier;

public final class StorageCountsPacket implements CustomPacketPayload {

    /** 包 id：StorageCountsPacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<StorageCountsPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p28"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, StorageCountsPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), StorageCountsPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static StorageCountsPacket decode(RegistryFriendlyByteBuf buf) { return new StorageCountsPacket(buf); }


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
    public StorageCountsPacket(FriendlyByteBuf buf) {
        this.containerId = buf.readVarInt();
        this.page = buf.readVarInt();
        int size = Math.max(0, Math.min(buf.readVarInt(), 81));
        this.counts = new String[size];
        for (int i = 0; i < size; i++) this.counts[i] = buf.readUtf(COUNT_UTF);
    }
    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(containerId);
        buf.writeVarInt(page);
        int size = Math.min(counts.length, 81);
        buf.writeVarInt(size);
        for (int i = 0; i < size; i++) buf.writeUtf(counts[i], COUNT_UTF);
    }
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        try {
            if (!ctx.serverSide()) {
                ctx.enqueueWork(() -> {
                    var h = com.anotherstar.lolipickaxe.api.ClientHandlersHolder.get();
                    h.setStorageCounts(containerId, counts);
                });
            }
        } finally {
            ctx.setHandled();
        }
    }
}
