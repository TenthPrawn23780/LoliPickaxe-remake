package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.TranslationTextComponent;

/** 客户端修改全局配置后同步到服务端，避免单人正常、联机/专用服务器仍读旧值。 */
public final class SetGlobalConfigPacket {

    private String key = "";
    private String value = "";

    public SetGlobalConfigPacket() {}

    public SetGlobalConfigPacket(String key, String value) {
        this.key = key == null ? "" : key;
        this.value = value == null ? "" : value;
    }

    public SetGlobalConfigPacket(PacketBuffer buf) {
        this.key = buf.readUtf(64);
        this.value = buf.readUtf(512);
    }

    public void encode(PacketBuffer buf) {
        buf.writeUtf(key, 64);
        buf.writeUtf(value, 512);
    }

    public void handle(PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (key == null || key.isEmpty()) return;
            // 只接受真实存在的配置字段，未知键直接丢弃，避免反射写入任意静态字段。
            if (!PacketHelper.hasConfigField(key)) return;
            // 全局配置影响所有玩家，只有服务器管理员可以修改；单人游戏里玩家本身就是管理员。
            if (!player.hasPermissions(2)) {
                player.displayClientMessage(
                        new TranslationTextComponent("message.lolipickaxe.not_operator"), true);
                return;
            }
            PacketHelper.setConfigField(key, value);
        });
    }
}
