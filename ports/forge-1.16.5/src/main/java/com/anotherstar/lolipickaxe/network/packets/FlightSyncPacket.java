package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.SPlayerAbilitiesPacket;

/** 客户端 → 服务端：同步萝莉持有者的飞行状态，服务端以此为准。 */
public final class FlightSyncPacket {

    private boolean flying;

    public FlightSyncPacket() {}

    public FlightSyncPacket(boolean flying) { this.flying = flying; }

    public FlightSyncPacket(PacketBuffer buf) { this.flying = buf.readBoolean(); }

    public void encode(PacketBuffer buf) { buf.writeBoolean(flying); }

    public void handle(PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (!PacketHelper.configBoolean("flyEnabled", true)) return;
            if (!ModNetwork.carriesFlightPickaxe(player)) return;
            boolean changed = !player.abilities.mayfly || player.abilities.flying != flying;
            player.abilities.mayfly = true;
            player.abilities.flying = flying;
            // 1.16.5 用能力包同步；等价于 1.20.1 的 ServerPlayer#onUpdateAbilities。
            if (changed && player.connection != null) {
                player.connection.send(new SPlayerAbilitiesPacket(player.abilities));
            }
        });
    }
}
