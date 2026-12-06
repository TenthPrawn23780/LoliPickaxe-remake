package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.storage.StorageSpecial;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.anotherstar.lolipickaxe.api.Constants;

import java.util.function.Supplier;

/** 服务端 -> 客户端：储物室特殊条目（液体/气体/热量/能量）及其占用格。 */
public final class SpecialEntriesPacket implements CustomPacketPayload {

    /** 包 id：SpecialEntriesPacket（见 PACKET-IDS.md）。 */
    public static final CustomPacketPayload.Type<SpecialEntriesPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "special_entries"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, SpecialEntriesPacket> STREAM_CODEC =
            StreamCodec.<RegistryFriendlyByteBuf, SpecialEntriesPacket>of((buf, pkt) -> pkt.encode(buf), SpecialEntriesPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static SpecialEntriesPacket decode(RegistryFriendlyByteBuf buf) { return new SpecialEntriesPacket(buf); }

    /** 热量等数量字符串可能长达 1001 位（10^1000），上限必须大于它，否则会被截断成错误值。 */
    private static final int COUNT_UTF = 1200;

    private int containerId;
    private StorageSpecial[] entries = new StorageSpecial[0];

    public SpecialEntriesPacket() {}

    public SpecialEntriesPacket(int containerId, StorageSpecial[] entries) {
        this.containerId = containerId;
        this.entries = entries;
    }

    public SpecialEntriesPacket(FriendlyByteBuf buf) {
        this.containerId = buf.readVarInt();
        int size = Math.max(0, Math.min(buf.readVarInt(), 81));
        this.entries = new StorageSpecial[size];
        for (int i = 0; i < size; i++) {
            entries[i] = new StorageSpecial(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readUtf(256), buf.readUtf(256), buf.readUtf(COUNT_UTF));
        }
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(containerId);
        int size = Math.min(entries.length, 81);
        buf.writeVarInt(size);
        for (int i = 0; i < size; i++) {
            StorageSpecial e = entries[i];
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
                    h.setSpecialEntries(containerId, entries);
                });
            }
        } finally {
            ctx.setHandled();
        }
    }
}
