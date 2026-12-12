package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import java.util.function.Supplier;

public final class RefreshHeldItemPacket {
    public RefreshHeldItemPacket() {}
    public RefreshHeldItemPacket(PacketBuffer buf) {}
    public void encode(PacketBuffer buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) { ctx.setHandled(); }
}
