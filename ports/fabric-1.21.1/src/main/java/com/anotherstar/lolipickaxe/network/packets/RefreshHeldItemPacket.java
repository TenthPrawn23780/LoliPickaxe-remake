package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import net.minecraft.network.FriendlyByteBuf;
import java.util.function.Supplier;

public final class RefreshHeldItemPacket implements CustomPacketPayload {

    /** 包 id：RefreshHeldItemPacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<RefreshHeldItemPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p24"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, RefreshHeldItemPacket> STREAM_CODEC =
            StreamCodec.of(RefreshHeldItemPacket::encode, RefreshHeldItemPacket::decode);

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
