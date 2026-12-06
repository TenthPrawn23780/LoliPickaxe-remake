package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;

public final class SetLinkFacePacket {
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
