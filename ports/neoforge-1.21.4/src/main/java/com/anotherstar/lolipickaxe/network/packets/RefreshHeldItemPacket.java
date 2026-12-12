package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.network.FriendlyByteBuf;
import java.util.function.Supplier;

public final class RefreshHeldItemPacket implements CustomPacketPayload {

    /** 包 id：RefreshHeldItemPacket（见 ports/PACKET-IDS.md）。 */
    public static final CustomPacketPayload.Type<RefreshHeldItemPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "refresh_held_item"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，字节格式与其它平台完全一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, RefreshHeldItemPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), RefreshHeldItemPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static RefreshHeldItemPacket decode(RegistryFriendlyByteBuf buf) { return new RefreshHeldItemPacket(buf); }
    public RefreshHeldItemPacket() {}
    public RefreshHeldItemPacket(FriendlyByteBuf buf) {}
    public void encode(FriendlyByteBuf buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) { ctx.setHandled(); }
}
