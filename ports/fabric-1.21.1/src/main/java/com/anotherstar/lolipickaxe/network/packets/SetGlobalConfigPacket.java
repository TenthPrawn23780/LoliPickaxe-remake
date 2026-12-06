package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import com.anotherstar.lolipickaxe.config.LoliConfig;
import net.minecraft.network.FriendlyByteBuf;

/** 客户端修改全局配置后同步到服务端，避免单人正常、联机/专用服务器仍读旧值。 */
public final class SetGlobalConfigPacket implements CustomPacketPayload {

    /** 包 id：SetGlobalConfigPacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<SetGlobalConfigPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p26"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, SetGlobalConfigPacket> STREAM_CODEC =
            StreamCodec.of(SetGlobalConfigPacket::encode, SetGlobalConfigPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static SetGlobalConfigPacket decode(RegistryFriendlyByteBuf buf) { return new SetGlobalConfigPacket(buf); }

    private String key = "";
    private String value = "";

    public SetGlobalConfigPacket() {}
    public SetGlobalConfigPacket(String key, String value) { this.key = key; this.value = value; }
    public SetGlobalConfigPacket(FriendlyByteBuf buf) { this.key = buf.readUtf(64); this.value = buf.readUtf(512); }
    public void encode(FriendlyByteBuf buf) { buf.writeUtf(key, 64); buf.writeUtf(value, 512); }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        com.anotherstar.lolipickaxe.network.packets.PacketHelper.work(ctx, player -> {
            if (key == null || key.isBlank()) return;
            if (!LoliConfig.guiOptionNames().contains(key)) return;
            // 全局配置影响所有玩家，只有服务器管理员可以修改；单人游戏里玩家本身就是管理员。
            if (!player.hasPermissions(2)) {
                player.displayClientMessage(
                        net.minecraft.network.chat.Component.translatable("message.lolipickaxe.not_operator"), true);
                return;
            }
            LoliConfig.set(key, value);
        });
    }
}
