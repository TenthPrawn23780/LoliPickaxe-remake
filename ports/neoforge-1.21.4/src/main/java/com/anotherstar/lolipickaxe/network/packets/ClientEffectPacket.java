package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.network.FriendlyByteBuf;
import java.util.function.Supplier;

public final class ClientEffectPacket implements CustomPacketPayload {

    /** 包 id：ClientEffectPacket（见 ports/PACKET-IDS.md）。 */
    public static final CustomPacketPayload.Type<ClientEffectPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "client_effect"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，字节格式与其它平台完全一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, ClientEffectPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), ClientEffectPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static ClientEffectPacket decode(RegistryFriendlyByteBuf buf) { return new ClientEffectPacket(buf); }
    private int type;
    private int ticks;
    public ClientEffectPacket() {}
    public ClientEffectPacket(int type, int ticks) { this.type = type; this.ticks = ticks; }
    public ClientEffectPacket(FriendlyByteBuf buf) { this.type = buf.readVarInt(); this.ticks = buf.readVarInt(); }
    public void encode(FriendlyByteBuf buf) { buf.writeVarInt(type); buf.writeVarInt(ticks); }
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        try {
            if (!ctx.serverSide()) {
                ctx.enqueueWork(() -> com.anotherstar.lolipickaxe.api.ClientHandlersHolder.get()
                        .showEffect(type, ticks));
            }
        } finally {
            ctx.setHandled();
        }
    }
}
