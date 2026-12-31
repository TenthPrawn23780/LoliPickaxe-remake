package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.ITextComponent;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TranslationTextComponent;

public final class ClearAllLolisPacket {
    public ClearAllLolisPacket() {}
    public ClearAllLolisPacket(PacketBuffer buf) {}
    public void encode(PacketBuffer buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 黑名单：氪金萝莉与普通萝莉都可以打开，使用各自物品的 Blacklist NBT。
            if (!(ModNetwork.heldPickaxe(player).getItem()
                    instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
            // 清场会删除全服实体萝莉，必须管理员权限。
            if (!player.hasPermissionLevel(2)) return;
            int removed = 0;
            MinecraftServer server = player.getServer();
            if (server == null) return;
            for (net.minecraft.world.server.ServerWorld level : server.getWorlds()) {
                // 不能用一个 6000 万格的包围盒去查：getEntitiesWithinAABB 会按 AABB 遍历
                // 区块段，相当于要把整个世界扫一遍，服务端主线程直接卡死（表现为「能动能渲染，
                // 但什么都不加载」）。这里改为遍历该维度**已加载**的实体，O(实体数)。
                for (net.minecraft.entity.Entity entity : level.getEntitiesIteratable()) {
                    if (!(entity instanceof com.anotherstar.lolipickaxe.entity.LoliEntity)) continue;
                    entity.remove();
                    removed++;
                }
            }
            // 萝莉退散：删除所有实体萝莉的配置文件（否则下次加载会按配置重新生成）。
            com.anotherstar.lolipickaxe.entity.LoliEntityRegistry.clearAll();
            LoliConfig.clearAllLolis = false;
            player.sendStatusMessage(new TranslationTextComponent("message.lolipickaxe.clear_all_lolis", removed), false);
        });
    }
}
