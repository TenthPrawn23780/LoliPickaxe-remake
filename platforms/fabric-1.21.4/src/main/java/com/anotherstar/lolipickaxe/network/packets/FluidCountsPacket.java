package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import net.minecraft.network.FriendlyByteBuf;

import java.util.function.Supplier;

/** 服务端 -> 客户端：同步储物室液体格（注册名 + BigInteger 字符串数量）。 */
public final class FluidCountsPacket implements CustomPacketPayload {

    /** 包 id：FluidCountsPacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<FluidCountsPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p7"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, FluidCountsPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), FluidCountsPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static FluidCountsPacket decode(RegistryFriendlyByteBuf buf) { return new FluidCountsPacket(buf); }


    /** BigInteger 数量字符串可达 1e9999 以上（堆叠上限不设限），UTF 上限须 > MAX_COUNT 位数(20001) 且 < 协议 32767。 */
    private static final int COUNT_UTF = 25000;

    private int containerId;
    private String[] ids = new String[0];
    private String[] amounts = new String[0];

    public FluidCountsPacket() {}

    public FluidCountsPacket(int containerId, String[] ids, String[] amounts) {
        this.containerId = containerId;
        this.ids = ids;
        this.amounts = amounts;
    }

    public FluidCountsPacket(FriendlyByteBuf buf) {
        this.containerId = buf.readVarInt();
        int size = Math.max(0, Math.min(buf.readVarInt(), 9));
        this.ids = new String[size];
        this.amounts = new String[size];
        for (int i = 0; i < size; i++) {
            this.ids[i] = buf.readUtf(256);
            this.amounts[i] = buf.readUtf(COUNT_UTF);
        }
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(containerId);
        int size = Math.min(ids.length, 9);
        buf.writeVarInt(size);
        for (int i = 0; i < size; i++) {
            buf.writeUtf(ids[i], 256);
            buf.writeUtf(i < amounts.length ? amounts[i] : "0", COUNT_UTF);
        }
    }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        try {
            if (!ctx.serverSide()) {
                ctx.enqueueWork(() -> {
                    var h = com.anotherstar.lolipickaxe.api.ClientHandlersHolder.get();
                    h.setFluidCounts(containerId, ids, amounts);
                });
            }
        } finally {
            ctx.setHandled();
        }
    }
}
