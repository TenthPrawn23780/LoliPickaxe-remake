package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 服务端 -> 客户端：同步储物室液体格（注册名 + BigInteger 字符串数量）。 */
public final class FluidCountsPacket {

    private int containerId;
    private String[] ids = new String[0];
    private String[] amounts = new String[0];

    public FluidCountsPacket() {}

    public FluidCountsPacket(int containerId, String[] ids, String[] amounts) {
        this.containerId = containerId;
        this.ids = ids;
        this.amounts = amounts;
    }

    public FluidCountsPacket(FriendlyByteBuf buf) {
        this.containerId = buf.readVarInt();
        int size = Math.max(0, Math.min(buf.readVarInt(), 9));
        this.ids = new String[size];
        this.amounts = new String[size];
        for (int i = 0; i < size; i++) {
            this.ids[i] = buf.readUtf(256);
            this.amounts[i] = buf.readUtf(160);
        }
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(containerId);
        int size = Math.min(ids.length, 9);
        buf.writeVarInt(size);
        for (int i = 0; i < size; i++) {
            buf.writeUtf(ids[i], 256);
            buf.writeUtf(i < amounts.length ? amounts[i] : "0", 160);
        }
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        if (c.getDirection().getReceptionSide().isClient()) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                    net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> c.enqueueWork(() -> {
                        var mc = net.minecraft.client.Minecraft.getInstance();
                        if (mc.player != null && mc.player.containerMenu instanceof com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu menu
                                && menu.containerId == containerId) {
                            menu.setFluidCounts(ids, amounts);
                        }
                    }));
        }
        c.setPacketHandled(true);
    }
}
