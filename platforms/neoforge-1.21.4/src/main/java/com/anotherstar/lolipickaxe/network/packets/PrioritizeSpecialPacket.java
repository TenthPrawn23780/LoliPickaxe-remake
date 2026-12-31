package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.anotherstar.lolipickaxe.api.Constants;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import net.minecraft.network.FriendlyByteBuf;


/** 点击特殊条目：把它移到最前，链接方块优先输出。 */
public final class PrioritizeSpecialPacket implements CustomPacketPayload {

    /** 包 id：PrioritizeSpecialPacket（见 ports/PACKET-IDS.md）。 */
    public static final CustomPacketPayload.Type<PrioritizeSpecialPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "prioritize_special"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，字节格式与其它平台完全一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, PrioritizeSpecialPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), PrioritizeSpecialPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static PrioritizeSpecialPacket decode(RegistryFriendlyByteBuf buf) { return new PrioritizeSpecialPacket(buf); }

    private int kind;
    private String id = "";

    public PrioritizeSpecialPacket() {}

    public PrioritizeSpecialPacket(int kind, String id) {
        this.kind = kind;
        this.id = id;
    }

    public PrioritizeSpecialPacket(FriendlyByteBuf buf) {
        this.kind = buf.readVarInt();
        this.id = buf.readUtf(256);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(kind);
        buf.writeUtf(id, 256);
    }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // kind / id 来自客户端：只接受合法种类与非空 id，menu 内部还会确认条目真实存在。
            if (kind < com.anotherstar.lolipickaxe.storage.StorageSpecial.FLUID
                    || kind > com.anotherstar.lolipickaxe.storage.StorageSpecial.ENERGY) return;
            if (id == null || id.isEmpty() || id.length() > 256) return;
            if (player.containerMenu instanceof LoliPickaxeMenu menu) {
                menu.prioritizeSpecial(kind, id);
            }
        });
    }
}
