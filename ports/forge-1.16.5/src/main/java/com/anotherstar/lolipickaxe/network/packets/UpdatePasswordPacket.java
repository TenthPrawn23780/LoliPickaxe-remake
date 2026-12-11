package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import net.minecraft.network.PacketBuffer;

/** 客户端修改全局密码（仅管理员）。 */
public final class UpdatePasswordPacket {

    private String password = "";

    public UpdatePasswordPacket() {}

    public UpdatePasswordPacket(String password) {
        this.password = password == null ? "" : password;
    }

    public UpdatePasswordPacket(PacketBuffer buf) { this.password = buf.readUtf(64); }

    public void encode(PacketBuffer buf) { buf.writeUtf(password, 64); }

    public void handle(PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (!player.hasPermissions(2)) return;
            String value = password.length() > 64 ? password.substring(0, 64) : password;
            PacketHelper.setConfigField("passwordValue", value);
        });
    }
}
