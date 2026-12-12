package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.resources.ResourceLocation;

public final class SpaceFoldingPacket implements CustomPacketPayload {

    /** 包 id：SpaceFoldingPacket（见 ports/PACKET-IDS.md）。 */
    public static final CustomPacketPayload.Type<SpaceFoldingPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "space_folding"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，字节格式与其它平台完全一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, SpaceFoldingPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), SpaceFoldingPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static SpaceFoldingPacket decode(RegistryFriendlyByteBuf buf) { return new SpaceFoldingPacket(buf); }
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
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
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
