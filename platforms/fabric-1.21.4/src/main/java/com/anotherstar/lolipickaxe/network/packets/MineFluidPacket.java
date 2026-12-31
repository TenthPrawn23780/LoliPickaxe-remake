package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import com.anotherstar.lolipickaxe.event.MiningEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;


/** 客户端准星对准液体时请求服务端结算。 */
public final class MineFluidPacket implements CustomPacketPayload {

    /** 包 id：MineFluidPacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<MineFluidPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p6"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, MineFluidPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), MineFluidPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static MineFluidPacket decode(RegistryFriendlyByteBuf buf) { return new MineFluidPacket(buf); }


    private BlockPos pos = BlockPos.ZERO;

    public MineFluidPacket() {}

    public MineFluidPacket(BlockPos pos) { this.pos = pos; }

    public MineFluidPacket(FriendlyByteBuf buf) { this.pos = buf.readBlockPos(); }

    public void encode(FriendlyByteBuf buf) { buf.writeBlockPos(pos); }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> MiningEvents.mineFluidAt(player, pos));
    }
}
