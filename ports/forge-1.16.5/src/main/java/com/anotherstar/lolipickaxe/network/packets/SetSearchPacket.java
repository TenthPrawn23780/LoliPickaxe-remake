package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.network.PacketBuffer;

/** 储物室搜索框文本。 */
public final class SetSearchPacket {

    private String text = "";

    public SetSearchPacket() {}

    public SetSearchPacket(String text) { this.text = text == null ? "" : text; }

    public SetSearchPacket(PacketBuffer buf) { this.text = buf.readUtf(64); }

    public void encode(PacketBuffer buf) { buf.writeUtf(text, 64); }

    public void handle(PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (!(player.containerMenu instanceof LoliPickaxeMenu)) return;
            // 搜索会重排容器并回写 NBT，按 tick 限流，防止伪造包刷屏。
            if (!ModNetwork.allowMenuAction(player, ModNetwork.ACTION_SEARCH)) return;
            ((LoliPickaxeMenu) player.containerMenu).setSearch(text);
        });
    }
}
