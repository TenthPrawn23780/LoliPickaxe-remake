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
                for (com.anotherstar.lolipickaxe.entity.LoliEntity entity :
                        level.getEntitiesWithinAABB(com.anotherstar.lolipickaxe.entity.LoliEntity.class,
                                new AxisAlignedBB(-3.0E7D, -3.0E7D, -3.0E7D, 3.0E7D, 3.0E7D, 3.0E7D))) {
                    entity.remove();
                    removed++;
                }
            }
            LoliConfig.clearAllLolis = false;
            player.sendStatusMessage(new TranslationTextComponent("message.lolipickaxe.clear_all_lolis", removed), false);
        });
    }
}
