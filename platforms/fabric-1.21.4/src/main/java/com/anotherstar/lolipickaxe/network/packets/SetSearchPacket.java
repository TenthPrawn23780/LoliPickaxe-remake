package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import net.minecraft.network.FriendlyByteBuf;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.network.ModNetwork;

public final class SetSearchPacket implements CustomPacketPayload {

    /** 包 id：SetSearchPacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<SetSearchPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p5"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, SetSearchPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), SetSearchPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static SetSearchPacket decode(RegistryFriendlyByteBuf buf) { return new SetSearchPacket(buf); }

    private String text = "";

    public SetSearchPacket() {}

    public SetSearchPacket(String text) { this.text = text == null ? "" : text; }

    public SetSearchPacket(FriendlyByteBuf buf) { this.text = buf.readUtf(64); }

    public void encode(FriendlyByteBuf buf) { buf.writeUtf(text, 64); }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (!(player.containerMenu instanceof LoliPickaxeMenu menu)) return;
            // 搜索会重排容器并回写 NBT，按 tick 限流，防止伪造包刷屏。
            if (!ModNetwork.allowMenuAction(player, ModNetwork.ACTION_SEARCH)) return;
            menu.setSearch(text);
        });
    }
}
