package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.server.ServerWorld;

import java.util.List;

/** 管理员清场：删除全服所有实体萝莉。 */
public final class ClearAllLolisPacket {

    public ClearAllLolisPacket() {}

    public ClearAllLolisPacket(PacketBuffer buf) {}

    public void encode(PacketBuffer buf) {}

    public void handle(PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 黑名单：氪金萝莉与普通萝莉都可以打开，使用各自物品的 Blacklist NBT。
            if (!(ModNetwork.heldPickaxe(player).getItem() instanceof SmallLoliPickaxeItem)) return;
            // 清场会删除全服实体萝莉，必须管理员权限。
            if (!player.hasPermissions(2)) return;
            int removed = 0;
            if (player.getServer() == null) return;
            for (ServerWorld level : player.getServer().getAllLevels()) {
                List<LoliEntity> entities = level.getEntitiesOfClass(LoliEntity.class,
                        new AxisAlignedBB(-3.0E7D, -3.0E7D, -3.0E7D, 3.0E7D, 3.0E7D, 3.0E7D),
                        entity -> true);
                for (LoliEntity entity : entities) {
                    entity.remove();
                    removed++;
                }
            }
            PacketHelper.setConfigBoolean("clearAllLolis", false);
            player.displayClientMessage(
                    new TranslationTextComponent("message.lolipickaxe.clear_all_lolis",
                            Integer.valueOf(removed)), false);
        });
    }
}
