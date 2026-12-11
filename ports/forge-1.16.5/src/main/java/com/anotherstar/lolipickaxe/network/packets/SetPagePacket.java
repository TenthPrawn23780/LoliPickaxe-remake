package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage;
import net.minecraft.network.PacketBuffer;

/** 储物室跳转到指定页（绝对页码）。 */
public final class SetPagePacket {

    private int page;

    public SetPagePacket() { this(0); }

    public SetPagePacket(int page) { this.page = page; }

    public SetPagePacket(PacketBuffer buf) { this.page = buf.readVarInt(); }

    public void encode(PacketBuffer buf) { buf.writeVarInt(Math.max(0, page)); }

    public void handle(PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (!(player.containerMenu instanceof LoliPickaxeMenu)) return;
            LoliPickaxeMenu menu = (LoliPickaxeMenu) player.containerMenu;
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
