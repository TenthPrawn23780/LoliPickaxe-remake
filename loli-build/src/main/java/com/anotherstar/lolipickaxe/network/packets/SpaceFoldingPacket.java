package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraftforge.network.NetworkEvent;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import java.util.function.Supplier;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.resources.ResourceLocation;

public final class SpaceFoldingPacket {
    private String dim = "";
    private double x, y, z;
    public SpaceFoldingPacket() {}
    public SpaceFoldingPacket(String dim, double x, double y, double z) {
        this.dim = dim == null ? "" : dim; this.x = x; this.y = y; this.z = z;
    }
    public SpaceFoldingPacket(FriendlyByteBuf buf) {
        this.dim = buf.readUtf(256); this.x = buf.readDouble(); this.y = buf.readDouble(); this.z = buf.readDouble();
    }
    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(dim, 256); buf.writeDouble(x); buf.writeDouble(y); buf.writeDouble(z);
    }
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            // 黑名单：氪金萝莉与普通萝莉都可以打开，使用各自物品的 Blacklist NBT。
            if (!(ModNetwork.heldPickaxe(player).getItem()
                    instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
            if (dim.isEmpty()) return;
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return;
            if (Math.abs(x) > 3.0E7D || Math.abs(y) > 3.0E7D || Math.abs(z) > 3.0E7D) return;
            ResourceLocation rl = ResourceLocation.tryParse(dim);
            if (rl == null) return;
            var server = player.getServer();
            if (server == null) return;
            var level = server.getLevel(net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.DIMENSION, rl));
            if (level == null) return;
            player.teleportTo(level, x, y, z, player.getYRot(), player.getXRot());
            player.displayClientMessage(Component.translatable("message.lolipickaxe.space_folding"), true);
        });
    }
}
