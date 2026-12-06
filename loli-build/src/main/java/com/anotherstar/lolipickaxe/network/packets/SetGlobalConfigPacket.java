package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.config.LoliConfig;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

/** 客户端修改全局配置后同步到服务端，避免单人正常、联机/专用服务器仍读旧值。 */
public final class SetGlobalConfigPacket {
    private String key = "";
    private String value = "";

    public SetGlobalConfigPacket() {}
    public SetGlobalConfigPacket(String key, String value) { this.key = key; this.value = value; }
    public SetGlobalConfigPacket(FriendlyByteBuf buf) { this.key = buf.readUtf(64); this.value = buf.readUtf(512); }
    public void encode(FriendlyByteBuf buf) { buf.writeUtf(key, 64); buf.writeUtf(value, 512); }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        com.anotherstar.lolipickaxe.network.packets.PacketHelper.work(ctx, player -> {
            if (key == null || key.isBlank()) return;
            if (!LoliConfig.guiOptionNames().contains(key)) return;
            LoliConfig.set(key, value);
        });
    }
}
