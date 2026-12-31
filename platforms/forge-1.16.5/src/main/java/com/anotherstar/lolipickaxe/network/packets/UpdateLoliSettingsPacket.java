package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;

public final class UpdateLoliSettingsPacket {
    public UpdateLoliSettingsPacket() {}
    public UpdateLoliSettingsPacket(PacketBuffer buf) {}
    public void encode(PacketBuffer buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (!(player.openContainer instanceof LoliPickaxeMenu)) return;
            LoliPickaxeMenu menu = (LoliPickaxeMenu) player.openContainer;
            menu.savePage();
        });
    }
}
