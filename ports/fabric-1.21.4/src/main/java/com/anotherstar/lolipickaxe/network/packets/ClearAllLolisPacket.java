package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.world.phys.AABB;

public final class ClearAllLolisPacket implements CustomPacketPayload {

    /** 包 id：ClearAllLolisPacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<ClearAllLolisPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p31"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, ClearAllLolisPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), ClearAllLolisPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static ClearAllLolisPacket decode(RegistryFriendlyByteBuf buf) { return new ClearAllLolisPacket(buf); }

    public ClearAllLolisPacket() {}
    public ClearAllLolisPacket(FriendlyByteBuf buf) {}
    public void encode(FriendlyByteBuf buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 黑名单：氪金萝莉与普通萝莉都可以打开，使用各自物品的 Blacklist NBT。
            if (!(ModNetwork.heldPickaxe(player).getItem()
                    instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
            // 清场会删除全服实体萝莉，必须管理员权限。
            if (!player.hasPermissions(2)) return;
            int removed = 0;
            var server = player.getServer();
            if (server == null) return;
            for (net.minecraft.server.level.ServerLevel level : server.getAllLevels()) {
                for (com.anotherstar.lolipickaxe.entity.LoliEntity entity :
                        level.getEntitiesOfClass(com.anotherstar.lolipickaxe.entity.LoliEntity.class,
                                new AABB(-3.0E7D, -3.0E7D, -3.0E7D, 3.0E7D, 3.0E7D, 3.0E7D))) {
                    entity.discard();
                    removed++;
                }
            }
            LoliConfig.clearAllLolis = false;
            player.displayClientMessage(Component.translatable("message.lolipickaxe.clear_all_lolis", removed), false);
        });
    }
}
