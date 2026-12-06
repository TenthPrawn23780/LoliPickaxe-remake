package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import java.util.function.Supplier;

public final class SetSearchPacket {
    private String text = "";

    public SetSearchPacket() {}

    public SetSearchPacket(String text) { this.text = text == null ? "" : text; }

    public SetSearchPacket(FriendlyByteBuf buf) { this.text = buf.readUtf(64); }

    public void encode(FriendlyByteBuf buf) { buf.writeUtf(text, 64); }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            if (!(player.containerMenu instanceof LoliPickaxeMenu menu)) return;
            // 搜索会重排容器并回写 NBT，按 tick 限流，防止伪造包刷屏。
            if (!ModNetwork.allowMenuAction(player, ModNetwork.ACTION_SEARCH)) return;
            menu.setSearch(text);
        });
    }
}
