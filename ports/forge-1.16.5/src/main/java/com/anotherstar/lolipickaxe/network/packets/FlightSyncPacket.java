package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.network.ModNetwork;

public final class FlightSyncPacket {
    private boolean flying;
    public FlightSyncPacket() {}
    public FlightSyncPacket(boolean flying) { this.flying = flying; }
    public FlightSyncPacket(PacketBuffer buf) { this.flying = buf.readBoolean(); }
    public void encode(PacketBuffer buf) { buf.writeBoolean(flying); }
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (!LoliConfig.flyEnabled || !ModNetwork.carriesFlightPickaxe(player)) return;
            PlayerAbilities abilities = player.abilities;
            boolean changed = !abilities.mayfly || abilities.flying != flying;
            abilities.mayfly = true;
            abilities.flying = flying;
            if (changed) player.sendPlayerAbilities();
        });
    }
}
