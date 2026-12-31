package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.ITextComponent;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.util.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.util.RegistryKey;

public final class SpaceFoldingPacket {
    private String dim = "";
    private double x, y, z;
    public SpaceFoldingPacket() {}
    public SpaceFoldingPacket(String dim, double x, double y, double z) {
        this.dim = dim == null ? "" : dim; this.x = x; this.y = y; this.z = z;
    }
    public SpaceFoldingPacket(PacketBuffer buf) {
        this.dim = buf.readString(256); this.x = buf.readDouble(); this.y = buf.readDouble(); this.z = buf.readDouble();
    }
    public void encode(PacketBuffer buf) {
        buf.writeString(dim, 256); buf.writeDouble(x); buf.writeDouble(y); buf.writeDouble(z);
    }
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 黑名单：氪金萝莉与普通萝莉都可以打开，使用各自物品的 Blacklist NBT。
            if (!(ModNetwork.heldPickaxe(player).getItem()
                    instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
            if (dim.isEmpty()) return;
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return;
            if (Math.abs(x) > 3.0E7D || Math.abs(y) > 3.0E7D || Math.abs(z) > 3.0E7D) return;
            ResourceLocation rl = com.anotherstar.lolipickaxe.LoliPickaxe.tryResourceLocation(dim);
            if (rl == null) return;
            MinecraftServer server = player.getServer();
            if (server == null) return;
            net.minecraft.world.server.ServerWorld level = server.getWorld(net.minecraft.util.RegistryKey.getOrCreateKey(
                    net.minecraft.util.registry.Registry.WORLD_KEY, rl));
            if (level == null) return;
            player.teleport(level, x, y, z, player.rotationYaw, player.rotationPitch);
            player.sendStatusMessage(new TranslationTextComponent("message.lolipickaxe.space_folding"), true);
        });
    }
}
