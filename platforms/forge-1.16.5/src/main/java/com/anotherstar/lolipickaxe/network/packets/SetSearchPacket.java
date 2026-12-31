package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.network.ModNetwork;

public final class SetSearchPacket {
    private String text = "";

    public SetSearchPacket() {}

    public SetSearchPacket(String text) { this.text = text == null ? "" : text; }

    public SetSearchPacket(PacketBuffer buf) { this.text = buf.readString(64); }

    public void encode(PacketBuffer buf) { buf.writeString(text, 64); }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (!(player.openContainer instanceof LoliPickaxeMenu)) return;
            LoliPickaxeMenu menu = (LoliPickaxeMenu) player.openContainer;
            // 搜索会重排容器并回写 NBT，按 tick 限流，防止伪造包刷屏。
            if (!ModNetwork.allowMenuAction(player, ModNetwork.ACTION_SEARCH)) return;
            menu.setSearch(text);
        });
    }
}
