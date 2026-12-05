package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import java.util.function.Supplier;

public final class UpdateLoliSettingsPacket {
    public UpdateLoliSettingsPacket() {}
    public UpdateLoliSettingsPacket(FriendlyByteBuf buf) {}
    public void encode(FriendlyByteBuf buf) {}
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            if (!(player.containerMenu instanceof LoliPickaxeMenu menu)) return;
            menu.savePage();
        });
    }
}
