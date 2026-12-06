package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.network.ModNetwork;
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
            if (!ModNetwork.allowMenuAction(player, ModNetwork.ACTION_PAGE)) return;
            // 客户端传来的页码一律不可信：先按硬上限钳制，再按升级等级决定的页数上限钳制。
            int target = PagedPickaxeStorage.clampPage(page);
            if (!PagedPickaxeStorage.isLoliPickaxe(menu.pickaxe())) {
                target = Math.min(target, menu.maxPage());
            }
            if (target < 0 || target > PagedPickaxeStorage.MAX_PAGE) return;
            if (target == menu.page()) return;
            menu.savePage();
            menu.setPage(target);
            PagedPickaxeStorage.setCurPage(menu.pickaxe(), target);
        });
    }
}
