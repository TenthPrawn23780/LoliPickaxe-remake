package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.event.MiningEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;


/** 客户端准星对准液体时请求服务端结算。 */
public final class MineFluidPacket {

    private BlockPos pos = BlockPos.ZERO;

    public MineFluidPacket() {}

    public MineFluidPacket(BlockPos pos) { this.pos = pos; }

    public MineFluidPacket(FriendlyByteBuf buf) { this.pos = buf.readBlockPos(); }

    public void encode(FriendlyByteBuf buf) { buf.writeBlockPos(pos); }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> MiningEvents.mineFluidAt(player, pos));
    }
}
