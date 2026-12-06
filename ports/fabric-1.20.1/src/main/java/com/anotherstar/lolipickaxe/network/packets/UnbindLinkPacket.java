package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;


/** 删除链接方块绑定。 */
public final class UnbindLinkPacket {

    private BlockPos pos = BlockPos.ZERO;

    public UnbindLinkPacket() {}

    public UnbindLinkPacket(BlockPos pos) { this.pos = pos; }

    public UnbindLinkPacket(FriendlyByteBuf buf) { this.pos = buf.readBlockPos(); }

    public void encode(FriendlyByteBuf buf) { buf.writeBlockPos(pos); }

    /** Fabric 版暂不提供储物室链接方块：包体保留（协议 id 不变），处理为空操作。 */
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        // 无链接方块，忽略。
    }
}
