package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraftforge.network.NetworkEvent;
import com.anotherstar.lolipickaxe.link.StorageLinkMenu;
import com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity;
import java.util.function.Supplier;

public final class SetLinkFacePacket {
    private BlockPos pos = BlockPos.ZERO;
    private int face;
    private int mode;
    private int type;
    public SetLinkFacePacket() {}
    public SetLinkFacePacket(BlockPos pos, int face, int mode, int type) { this.pos = pos; this.face = face; this.mode = mode; this.type = type; }
    public SetLinkFacePacket(FriendlyByteBuf buf) { this.pos = buf.readBlockPos(); this.face = buf.readVarInt(); this.mode = buf.readVarInt(); this.type = buf.readVarInt(); }
    public void encode(FriendlyByteBuf buf) { buf.writeBlockPos(pos); buf.writeVarInt(face); buf.writeVarInt(mode); buf.writeVarInt(type); }
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            if (player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > 64.0D) return;
            if (!(player.level().getBlockEntity(pos) instanceof StorageLinkBlockEntity link)) return;
            if (!(player.containerMenu instanceof StorageLinkMenu menu)) return;
            link.setFace(face, mode);
            link.setType(face, type);
            menu.setFaceLocal(face, mode);
            menu.setTypeLocal(face, type);
        });
    }
}
