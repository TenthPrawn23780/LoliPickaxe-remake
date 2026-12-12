package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import com.anotherstar.lolipickaxe.config.LoliConfig;

public final class UpdatePasswordPacket {
    private String password = "";
    public UpdatePasswordPacket() {}
    public UpdatePasswordPacket(String password) { this.password = password; }
    public UpdatePasswordPacket(PacketBuffer buf) { this.password = buf.readString(64); }
    public void encode(PacketBuffer buf) { buf.writeString(password, 64); }
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (!player.hasPermissionLevel(2)) return;
            LoliConfig.passwordValue = password.length() > 64 ? password.substring(0, 64) : password;
        });
    }
}
