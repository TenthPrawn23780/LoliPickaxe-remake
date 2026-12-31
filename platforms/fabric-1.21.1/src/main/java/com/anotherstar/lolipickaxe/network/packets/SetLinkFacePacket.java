package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;
import com.anotherstar.lolipickaxe.link.StorageLinkMenu;
import com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity;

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
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 面 / 模式 / 类型都来自客户端，先做范围校验。
            if (face < 0 || face > 5) return;
            if (mode < StorageLinkBlockEntity.FACE_NONE || mode > StorageLinkBlockEntity.FACE_OUTPUT) return;
            if (type < StorageLinkBlockEntity.TYPE_ITEM || type > StorageLinkBlockEntity.TYPE_HEAT) return;
            if (player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > 64.0D) return;
            if (!(player.containerMenu instanceof StorageLinkMenu menu)) return;
            // 必须是为这个方块打开的界面，避免「在 A 的界面里改 B」。
            if (!menu.pos().equals(pos)) return;
            if (!(player.level().getBlockEntity(pos) instanceof StorageLinkBlockEntity link)) return;
            // 只允许所有者（或 OP）改配置，否则附近任何人都能篡改别人的物流方向。
            if (!link.canConfigure(player)) return;
            link.setFace(face, mode);
            link.setType(face, type);
            menu.setFaceLocal(face, mode);
            menu.setTypeLocal(face, type);
        });
    }
}
