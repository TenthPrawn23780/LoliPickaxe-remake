package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.world.phys.AABB;

public final class ClearAllLolisPacket implements CustomPacketPayload {

    /** 包 id：ClearAllLolisPacket（见 ports/PACKET-IDS.md）。 */
    public static final CustomPacketPayload.Type<ClearAllLolisPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "clear_all_lolis"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，字节格式与其它平台完全一致。 */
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
                // 不能用 6000 万格的 AABB 去查：getEntitiesOfClass 会按 AABB 遍历区块段，
                // 相当于把整个世界扫一遍，服务端主线程直接卡死
                // （表现为「能动能渲染，但什么都不加载」）。改为遍历该维度已加载实体。
                for (net.minecraft.world.entity.Entity entity : level.getEntities().getAll()) {
                    if (!(entity instanceof com.anotherstar.lolipickaxe.entity.LoliEntity)) continue;
                    entity.discard();
                    removed++;
                }
            }
            // 萝莉退散：删除所有实体萝莉的配置文件（否则下次加载会按配置重新生成）。
            com.anotherstar.lolipickaxe.entity.LoliEntityRegistry.clearAll();
            LoliConfig.clearAllLolis = false;
            player.displayClientMessage(Component.translatable("message.lolipickaxe.clear_all_lolis", removed), false);
        });
    }
}
