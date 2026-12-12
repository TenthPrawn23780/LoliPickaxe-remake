package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import net.minecraft.network.PacketBuffer;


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

    public MoveSpecialPacket(PacketBuffer buf) {
        this.kind = buf.readVarInt();
        this.id = buf.readString(256);
        this.page = buf.readVarInt();
        this.slot = buf.readVarInt();
    }

    public void encode(PacketBuffer buf) {
        buf.writeVarInt(kind);
        buf.writeString(id, 256);
        buf.writeVarInt(page);
        buf.writeVarInt(slot);
    }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // kind / page / slot / id 全部来自客户端：先粗校验，menu 内部还会再按当前页校验一次。
            if (kind < com.anotherstar.lolipickaxe.storage.StorageSpecial.FLUID
                    || kind > com.anotherstar.lolipickaxe.storage.StorageSpecial.ENERGY) return;
            if (id == null || id.isEmpty() || id.length() > 256) return;
            if (slot < 0 || slot >= LoliPickaxeMenu.STORAGE_SLOTS) return;
            if (page < 0 || page > com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage.MAX_PAGE) return;
            if (player.openContainer instanceof LoliPickaxeMenu) { LoliPickaxeMenu menu = (LoliPickaxeMenu) player.openContainer;
                menu.moveSpecial(kind, id, page, slot);
            }
        });
    }
}
