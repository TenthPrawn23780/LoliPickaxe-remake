package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import java.util.function.Supplier;
import com.anotherstar.lolipickaxe.network.ModNetwork;

public final class FlightSyncPacket {
    private boolean flying;
    public FlightSyncPacket() {}
    public FlightSyncPacket(boolean flying) { this.flying = flying; }
    public FlightSyncPacket(FriendlyByteBuf buf) { this.flying = buf.readBoolean(); }
    public void encode(FriendlyByteBuf buf) { buf.writeBoolean(flying); }
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            if (!LoliConfig.flyEnabled || !ModNetwork.carriesFlightPickaxe(player)) return;
            var abilities = player.getAbilities();
            boolean changed = !abilities.mayfly || abilities.flying != flying;
            abilities.mayfly = true;
            abilities.flying = flying;
            if (changed) player.onUpdateAbilities();
        });
    }
}
