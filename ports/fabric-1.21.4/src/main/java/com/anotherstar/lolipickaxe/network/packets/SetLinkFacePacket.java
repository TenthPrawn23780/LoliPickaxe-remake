package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;

public final class SetLinkFacePacket implements CustomPacketPayload {

    /** 包 id：SetLinkFacePacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<SetLinkFacePacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p4"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, SetLinkFacePacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), SetLinkFacePacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static SetLinkFacePacket decode(RegistryFriendlyByteBuf buf) { return new SetLinkFacePacket(buf); }

    private BlockPos pos = BlockPos.ZERO;
    private int face;
    private int mode;
    private int type;
    public SetLinkFacePacket() {}
    public SetLinkFacePacket(BlockPos pos, int face, int mode, int type) { this.pos = pos; this.face = face; this.mode = mode; this.type = type; }
    public SetLinkFacePacket(FriendlyByteBuf buf) { this.pos = buf.readBlockPos(); this.face = buf.readVarInt(); this.mode = buf.readVarInt(); this.type = buf.readVarInt(); }
    public void encode(FriendlyByteBuf buf) { buf.writeBlockPos(pos); buf.writeVarInt(face); buf.writeVarInt(mode); buf.writeVarInt(type); }
    /** Fabric 版暂不提供储物室链接方块：包体保留（协议 id 不变），处理为空操作。 */
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        // 无链接方块，忽略。
    }
}
