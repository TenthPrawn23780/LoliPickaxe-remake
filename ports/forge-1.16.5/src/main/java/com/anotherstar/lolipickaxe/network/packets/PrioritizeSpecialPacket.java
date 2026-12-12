package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import net.minecraft.network.PacketBuffer;


/** 点击特殊条目：把它移到最前，链接方块优先输出。 */
public final class PrioritizeSpecialPacket {

    private int kind;
    private String id = "";

    public PrioritizeSpecialPacket() {}

    public PrioritizeSpecialPacket(int kind, String id) {
        this.kind = kind;
        this.id = id;
    }

    public PrioritizeSpecialPacket(PacketBuffer buf) {
        this.kind = buf.readVarInt();
        this.id = buf.readString(256);
    }

    public void encode(PacketBuffer buf) {
        buf.writeVarInt(kind);
        buf.writeString(id, 256);
    }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // kind / id 来自客户端：只接受合法种类与非空 id，menu 内部还会确认条目真实存在。
            if (kind < com.anotherstar.lolipickaxe.storage.StorageSpecial.FLUID
                    || kind > com.anotherstar.lolipickaxe.storage.StorageSpecial.ENERGY) return;
            if (id == null || id.isEmpty() || id.length() > 256) return;
            if (player.openContainer instanceof LoliPickaxeMenu) { LoliPickaxeMenu menu = (LoliPickaxeMenu) player.openContainer;
                menu.prioritizeSpecial(kind, id);
            }
        });
    }
}
