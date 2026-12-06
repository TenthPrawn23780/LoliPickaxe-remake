package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 点击特殊条目：把它移到最前，链接方块优先输出。 */
public final class PrioritizeSpecialPacket {

    private int kind;
    private String id = "";

    public PrioritizeSpecialPacket() {}

    public PrioritizeSpecialPacket(int kind, String id) {
        this.kind = kind;
        this.id = id;
    }

    public PrioritizeSpecialPacket(FriendlyByteBuf buf) {
        this.kind = buf.readVarInt();
        this.id = buf.readUtf(256);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(kind);
        buf.writeUtf(id, 256);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            // kind / id 来自客户端：只接受合法种类与非空 id，menu 内部还会确认条目真实存在。
            if (kind < com.anotherstar.lolipickaxe.storage.StorageSpecial.FLUID
                    || kind > com.anotherstar.lolipickaxe.storage.StorageSpecial.ENERGY) return;
            if (id == null || id.isEmpty() || id.length() > 256) return;
            if (player.containerMenu instanceof LoliPickaxeMenu menu) {
                menu.prioritizeSpecial(kind, id);
            }
        });
    }
}
