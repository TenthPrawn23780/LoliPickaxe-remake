package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import com.anotherstar.lolipickaxe.link.StorageLinkBlockEntity;
import com.anotherstar.lolipickaxe.link.StorageLinkMenu;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.BlockPos;

/** 配置链接方块的某一面：模式（无/输入/输出）与类型（物品/液体/气体/热量）。 */
public final class SetLinkFacePacket {

    private BlockPos pos = BlockPos.ZERO;
    private int face;
    private int mode;
    private int type;

    public SetLinkFacePacket() {}

    public SetLinkFacePacket(BlockPos pos, int face, int mode, int type) {
        this.pos = pos;
        this.face = face;
        this.mode = mode;
        this.type = type;
    }

    public SetLinkFacePacket(PacketBuffer buf) {
        this.pos = buf.readBlockPos();
        this.face = buf.readVarInt();
        this.mode = buf.readVarInt();
        this.type = buf.readVarInt();
    }

    public void encode(PacketBuffer buf) {
        buf.writeBlockPos(pos);
        buf.writeVarInt(face);
        buf.writeVarInt(mode);
        buf.writeVarInt(type);
    }

    public void handle(PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 面 / 模式 / 类型都来自客户端，先做范围校验。
            if (face < 0 || face > 5) return;
            if (mode < StorageLinkBlockEntity.FACE_NONE || mode > StorageLinkBlockEntity.FACE_OUTPUT) return;
            if (type < StorageLinkBlockEntity.TYPE_ITEM || type > StorageLinkBlockEntity.TYPE_HEAT) return;
            if (player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > 64.0D) return;
            if (!(player.containerMenu instanceof StorageLinkMenu)) return;
            StorageLinkMenu menu = (StorageLinkMenu) player.containerMenu;
            // 必须是为这个方块打开的界面，避免「在 A 的界面里改 B」。
            if (!menu.pos().equals(pos)) return;
            if (!(player.level.getBlockEntity(pos) instanceof StorageLinkBlockEntity)) return;
            StorageLinkBlockEntity link = (StorageLinkBlockEntity) player.level.getBlockEntity(pos);
            // 只允许所有者（或 OP）改配置，否则附近任何人都能篡改别人的物流方向。
            if (!link.canConfigure(player)) return;
            link.setFace(face, mode);
            link.setType(face, type);
            menu.setFaceLocal(face, mode);
            menu.setTypeLocal(face, type);
        });
    }
}
