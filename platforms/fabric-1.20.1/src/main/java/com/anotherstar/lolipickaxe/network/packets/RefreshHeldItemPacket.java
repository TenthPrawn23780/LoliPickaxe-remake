package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import java.util.function.Supplier;

public final class RefreshHeldItemPacket {
    public RefreshHeldItemPacket() {}
    public RefreshHeldItemPacket(FriendlyByteBuf buf) {}
    public void encode(FriendlyByteBuf buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) { ctx.setHandled(); }
}
