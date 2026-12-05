package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import java.util.function.Supplier;

public final class UpdatePasswordPacket {
    private String password = "";
    public UpdatePasswordPacket() {}
    public UpdatePasswordPacket(String password) { this.password = password; }
    public UpdatePasswordPacket(FriendlyByteBuf buf) { this.password = buf.readUtf(64); }
    public void encode(FriendlyByteBuf buf) { buf.writeUtf(password, 64); }
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            if (!player.hasPermissions(2)) return;
            LoliConfig.passwordValue = password.length() > 64 ? password.substring(0, 64) : password;
        });
    }
}
