package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 只同步发生变化的储物格数量（BigInteger 字符串）。 */
public final class StorageDeltaPacket {

    /** BigInteger 数量字符串最长约 1001 位（MAX_COUNT = 10^1000），上限必须大于它，否则数字会被截断成错误值。 */
    private static final int COUNT_UTF = 1200;

    private int containerId;
    private int[] slots = new int[0];
    private String[] counts = new String[0];

    public StorageDeltaPacket() {}

    public StorageDeltaPacket(int containerId, int[] slots, String[] counts) {
        this.containerId = containerId;
        this.slots = slots;
        this.counts = counts;
    }

    public StorageDeltaPacket(FriendlyByteBuf buf) {
        this.containerId = buf.readVarInt();
        int size = Math.max(0, Math.min(buf.readVarInt(), 81));
        this.slots = new int[size];
        this.counts = new String[size];
        for (int i = 0; i < size; i++) {
            slots[i] = buf.readVarInt();
            counts[i] = buf.readUtf(COUNT_UTF);
        }
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(containerId);
        int size = Math.min(slots.length, 81);
        buf.writeVarInt(size);
        for (int i = 0; i < size; i++) {
            buf.writeVarInt(slots[i]);
            buf.writeUtf(i < counts.length ? counts[i] : "0", COUNT_UTF);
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
                            menu.applyCountDelta(slots, counts);
                        }
                    }));
        }
        c.setPacketHandled(true);
    }
}
