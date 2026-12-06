package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import net.minecraft.network.FriendlyByteBuf;
import com.anotherstar.lolipickaxe.config.LoliConfig;

public final class UpdatePasswordPacket implements CustomPacketPayload {

    /** 包 id：UpdatePasswordPacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<UpdatePasswordPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p17"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdatePasswordPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), UpdatePasswordPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static UpdatePasswordPacket decode(RegistryFriendlyByteBuf buf) { return new UpdatePasswordPacket(buf); }

    private String password = "";
    public UpdatePasswordPacket() {}
    public UpdatePasswordPacket(String password) { this.password = password; }
    public UpdatePasswordPacket(FriendlyByteBuf buf) { this.password = buf.readUtf(64); }
    public void encode(FriendlyByteBuf buf) { buf.writeUtf(password, 64); }
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (!player.hasPermissions(2)) return;
            LoliConfig.passwordValue = password.length() > 64 ? password.substring(0, 64) : password;
        });
    }
}
