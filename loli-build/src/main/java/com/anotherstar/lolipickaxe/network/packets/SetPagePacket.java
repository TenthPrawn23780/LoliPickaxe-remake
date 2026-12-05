package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage;
import java.util.function.Supplier;

public final class SetPagePacket {
    private int page;
    public SetPagePacket() { this(0); }
    public SetPagePacket(int page) { this.page = page; }
    public SetPagePacket(FriendlyByteBuf buf) { this.page = buf.readVarInt(); }
    public void encode(FriendlyByteBuf buf) { buf.writeVarInt(Math.max(0, page)); }
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            if (!(player.containerMenu instanceof LoliPickaxeMenu menu)) return;
            if (menu.pickaxe().isEmpty()) return;
            int target = Math.max(0, page);
            if (!PagedPickaxeStorage.isLoliPickaxe(menu.pickaxe())) {
                target = Math.min(target, Math.max(0, PagedPickaxeStorage.pageCount(menu.pickaxe()) - 1));
            }
            menu.savePage();
            menu.setPage(target);
            PagedPickaxeStorage.setCurPage(menu.pickaxe(), target);
        });
    }
}
