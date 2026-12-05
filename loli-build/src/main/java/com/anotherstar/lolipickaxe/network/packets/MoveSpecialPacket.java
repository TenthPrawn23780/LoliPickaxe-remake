package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 在储物室内移动特殊条目到另一个空格。 */
public final class MoveSpecialPacket {

    private int kind;
    private String id = "";
    private int page;
    private int slot;

    public MoveSpecialPacket() {}

    public MoveSpecialPacket(int kind, String id, int page, int slot) {
        this.kind = kind;
        this.id = id;
        this.page = page;
        this.slot = slot;
    }

    public MoveSpecialPacket(FriendlyByteBuf buf) {
        this.kind = buf.readVarInt();
        this.id = buf.readUtf(256);
        this.page = buf.readVarInt();
        this.slot = buf.readVarInt();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(kind);
        buf.writeUtf(id, 256);
        buf.writeVarInt(page);
        buf.writeVarInt(slot);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            if (player.containerMenu instanceof LoliPickaxeMenu menu) {
                menu.moveSpecial(kind, id, page, slot);
            }
        });
    }
}
