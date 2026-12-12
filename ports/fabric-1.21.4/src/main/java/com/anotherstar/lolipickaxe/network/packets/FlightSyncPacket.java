package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import net.minecraft.network.FriendlyByteBuf;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.network.ModNetwork;

public final class FlightSyncPacket implements CustomPacketPayload {

    /** 包 id：FlightSyncPacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<FlightSyncPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p29"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, FlightSyncPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), FlightSyncPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static FlightSyncPacket decode(RegistryFriendlyByteBuf buf) { return new FlightSyncPacket(buf); }

    private boolean flying;
    public FlightSyncPacket() {}
    public FlightSyncPacket(boolean flying) { this.flying = flying; }
    public FlightSyncPacket(FriendlyByteBuf buf) { this.flying = buf.readBoolean(); }
    public void encode(FriendlyByteBuf buf) { buf.writeBoolean(flying); }
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (!LoliConfig.flyEnabled || !ModNetwork.carriesFlightPickaxe(player)) return;
            var abilities = player.getAbilities();
            boolean changed = !abilities.mayfly || abilities.flying != flying;
            abilities.mayfly = true;
            abilities.flying = flying;
            if (changed) player.onUpdateAbilities();
        });
    }
}
