package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.PacketBuffer;

/** 完全体左键：服务端按视线锥体选目标，客户端看不到实体也能攻击。 */
public final class UltimateAttackPacket {

    private int entityId = -1;

    public UltimateAttackPacket() {}

    public UltimateAttackPacket(int entityId) { this.entityId = entityId; }

    public UltimateAttackPacket(PacketBuffer buf) { this.entityId = buf.readVarInt(); }

    public void encode(PacketBuffer buf) { buf.writeVarInt(entityId); }

    public void handle(PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 只认主手氪金萝莉；被缴械/背包里的不触发。
            if (!(player.getMainHandItem().getItem() instanceof LoliPickaxeItem)) return;
            if (!Factorial.canUse(player.getMainHandItem(), player)) return;
            Entity found = player.level.getEntity(entityId);
            if (!(found instanceof LivingEntity) && player.getServer() != null) {
                for (ServerPlayerEntity candidate : player.getServer().getPlayerList().getPlayers()) {
                    if (candidate.getId() == entityId) {
                        found = candidate;
                        break;
                    }
                }
            }
            if (!(found instanceof LivingEntity)) return;
            LivingEntity target = (LivingEntity) found;
            if (target == player || target.removed || !target.isAlive()) return;
            if (player.distanceToSqr(target) > 64.0D * 64.0D) return;
            LoliCombat.hitWithLoli(target, player, true);
        });
    }
}
