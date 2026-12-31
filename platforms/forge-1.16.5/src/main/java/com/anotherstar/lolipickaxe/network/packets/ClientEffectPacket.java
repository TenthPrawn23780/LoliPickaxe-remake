package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import java.util.function.Supplier;

public final class ClientEffectPacket {
    private int type;
    private int ticks;
    public ClientEffectPacket() {}
    public ClientEffectPacket(int type, int ticks) { this.type = type; this.ticks = ticks; }
    public ClientEffectPacket(PacketBuffer buf) { this.type = buf.readVarInt(); this.ticks = buf.readVarInt(); }
    public void encode(PacketBuffer buf) { buf.writeVarInt(type); buf.writeVarInt(ticks); }
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        try {
            if (!ctx.serverSide()) {
                ctx.enqueueWork(() -> com.anotherstar.lolipickaxe.api.ClientHandlersHolder.get()
                        .showEffect(type, ticks));
            }
        } finally {
            ctx.setHandled();
        }
    }
}
