package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

public final class RefreshHeldItemPacket {
    public RefreshHeldItemPacket() {}
    public RefreshHeldItemPacket(FriendlyByteBuf buf) {}
    public void encode(FriendlyByteBuf buf) {}
    public void handle(Supplier<NetworkEvent.Context> ctx) { ctx.get().setPacketHandled(true); }
}
