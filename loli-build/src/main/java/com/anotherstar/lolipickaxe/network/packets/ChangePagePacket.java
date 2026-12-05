package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage;
import java.util.function.Supplier;

public final class ChangePagePacket {
    private int delta;
    public ChangePagePacket() { this(1); }
    public ChangePagePacket(int delta) { this.delta = delta; }
    public ChangePagePacket(FriendlyByteBuf buf) { this.delta = buf.readVarInt(); }
    public void encode(FriendlyByteBuf buf) { buf.writeVarInt(delta); }
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            if (!(player.containerMenu instanceof LoliPickaxeMenu menu)) return;
            if (menu.pickaxe().isEmpty()) return;
            int page;
            if (PagedPickaxeStorage.isLoliPickaxe(menu.pickaxe())) {
                // 氪金萝莉：只向前无限开新页，后退到 0 为止，不做首尾循环。
                page = Math.max(0, menu.page() + delta);
            } else {
                int pages = PagedPickaxeStorage.pageCount(menu.pickaxe());
                page = Math.floorMod(menu.page() + delta, Math.max(1, pages));
            }
            menu.savePage();
            menu.setPage(page);
            PagedPickaxeStorage.setCurPage(menu.pickaxe(), page);
        });
    }
}
