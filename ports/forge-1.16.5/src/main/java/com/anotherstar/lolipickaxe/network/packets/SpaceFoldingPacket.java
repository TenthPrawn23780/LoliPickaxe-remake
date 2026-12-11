package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.network.PacketBuffer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

/** 空间折叠：按「维度注册名 + 坐标」跨维度传送。 */
public final class SpaceFoldingPacket {

    private String dim = "";
    private double x;
    private double y;
    private double z;

    public SpaceFoldingPacket() {}

    public SpaceFoldingPacket(String dim, double x, double y, double z) {
        this.dim = dim == null ? "" : dim;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public SpaceFoldingPacket(PacketBuffer buf) {
        this.dim = buf.readUtf(256);
        this.x = buf.readDouble();
        this.y = buf.readDouble();
        this.z = buf.readDouble();
    }

    public void encode(PacketBuffer buf) {
        buf.writeUtf(dim, 256);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
    }

    public void handle(PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 必须身上有萝莉镐，避免任意客户端把玩家传送到任意坐标。
            if (!(ModNetwork.heldPickaxe(player).getItem() instanceof SmallLoliPickaxeItem)) return;
            if (dim.isEmpty()) return;
            // 坐标来自客户端：NaN / Infinity / 越界值一律拒绝。
            if (Double.isNaN(x) || Double.isInfinite(x)
                    || Double.isNaN(y) || Double.isInfinite(y)
                    || Double.isNaN(z) || Double.isInfinite(z)) return;
            if (Math.abs(x) > 3.0E7D || Math.abs(y) > 3.0E7D || Math.abs(z) > 3.0E7D) return;
            ResourceLocation targetId = ResourceLocation.tryParse(dim);
            if (targetId == null) return;
            MinecraftServer server = player.getServer();
            if (server == null) return;
            // 1.16.5 没有 1.20.1 的 RegistryKey.create(Registries.DIMENSION, id)，
            // 直接遍历已加载的世界比对维度注册名，只允许传送到真实存在的维度。
            ServerWorld target = null;
            for (ServerWorld candidate : server.getAllLevels()) {
                if (candidate.dimension().location().equals(targetId)) {
                    target = candidate;
                    break;
                }
            }
            if (target == null) return;
            // 1.16.5 的 changeDimension 返回「新的」ServerPlayerEntity（旧对象已被移除），
            // 后续传送必须作用于返回值，否则玩家实际不会到达目标维度/坐标。
            if (target != player.level) {
                player = (net.minecraft.entity.player.ServerPlayerEntity) player.changeDimension(target);
                if (player == null) return;
            }
            player.moveTo(x, y, z, player.yRot, player.xRot);
            if (player.connection != null) {
                player.connection.teleport(x, y, z, player.yRot, player.xRot);
            }
            player.displayClientMessage(
                    new TranslationTextComponent("message.lolipickaxe.space_folding"), true);
        });
    }
}
