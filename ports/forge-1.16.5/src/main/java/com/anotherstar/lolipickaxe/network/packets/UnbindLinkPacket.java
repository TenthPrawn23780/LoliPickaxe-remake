package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.network.PacketBuffer;


/** 删除链接方块绑定。 */
public final class UnbindLinkPacket {

    private BlockPos pos = BlockPos.ZERO;

    public UnbindLinkPacket() {}

    public UnbindLinkPacket(BlockPos pos) { this.pos = pos; }

    public UnbindLinkPacket(PacketBuffer buf) { this.pos = buf.readBlockPos(); }

    public void encode(PacketBuffer buf) { buf.writeBlockPos(pos); }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (player.getDistanceSq(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > 64.0D) return;
            if (!(player.world.getTileEntity(pos) instanceof StorageLinkBlockEntity)) return;
            StorageLinkBlockEntity link = (StorageLinkBlockEntity) player.world.getTileEntity(pos);
            // 解绑会把别人的自动化直接停掉：只有所有者（或 OP）可以操作。
            if (!link.canConfigure(player)) return;
            link.unbind();
        });
    }
}
