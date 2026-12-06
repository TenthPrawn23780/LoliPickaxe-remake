package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;


/** 删除链接方块绑定。 */
public final class UnbindLinkPacket implements CustomPacketPayload {

    /** 包 id：UnbindLinkPacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<UnbindLinkPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p8"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, UnbindLinkPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), UnbindLinkPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static UnbindLinkPacket decode(RegistryFriendlyByteBuf buf) { return new UnbindLinkPacket(buf); }


    private BlockPos pos = BlockPos.ZERO;

    public UnbindLinkPacket() {}

    public UnbindLinkPacket(BlockPos pos) { this.pos = pos; }

    public UnbindLinkPacket(FriendlyByteBuf buf) { this.pos = buf.readBlockPos(); }

    public void encode(FriendlyByteBuf buf) { buf.writeBlockPos(pos); }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > 64.0D) return;
            if (!(player.level().getBlockEntity(pos) instanceof StorageLinkBlockEntity link)) return;
            // 解绑会把别人的自动化直接停掉：只有所有者（或 OP）可以操作。
            if (!link.canConfigure(player)) return;
            link.unbind();
        });
    }
}
