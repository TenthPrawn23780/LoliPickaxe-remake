package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.config.LoliConfig;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.TranslationTextComponent;

/** 客户端修改全局配置后同步到服务端，避免单人正常、联机/专用服务器仍读旧值。 */
public final class SetGlobalConfigPacket {
    private String key = "";
    private String value = "";

    public SetGlobalConfigPacket() {}
    public SetGlobalConfigPacket(String key, String value) { this.key = key; this.value = value; }
    public SetGlobalConfigPacket(PacketBuffer buf) { this.key = buf.readString(64); this.value = buf.readString(512); }
    public void encode(PacketBuffer buf) { buf.writeString(key, 64); buf.writeString(value, 512); }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        com.anotherstar.lolipickaxe.network.packets.PacketHelper.work(ctx, player -> {
            if (key == null || key.trim().isEmpty()) return;
            if (!LoliConfig.guiOptionNames().contains(key)) return;
            // 全局配置影响所有玩家，只有服务器管理员可以修改；单人游戏里玩家本身就是管理员。
            if (!player.hasPermissionLevel(2)) {
                player.sendStatusMessage(
                        new TranslationTextComponent("message.lolipickaxe.not_operator"), true);
                return;
            }
            LoliConfig.set(key, value);
        });
    }
}
