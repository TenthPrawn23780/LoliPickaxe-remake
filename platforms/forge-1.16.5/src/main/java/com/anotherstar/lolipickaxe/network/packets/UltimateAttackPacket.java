package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import net.minecraft.network.PacketBuffer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.entity.player.ServerPlayerEntity;


/** 完全体左键：服务端按视线锥体选目标，客户端看不到实体也能攻击。 */
public final class UltimateAttackPacket {

    private int entityId = -1;

    public UltimateAttackPacket() {}
    public UltimateAttackPacket(int entityId) { this.entityId = entityId; }
    public UltimateAttackPacket(PacketBuffer buf) { this.entityId = buf.readVarInt(); }

    public void encode(PacketBuffer buf) { buf.writeVarInt(entityId); }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 只认主手氪金萝莉；被缴械/背包里的不触发。
            if (!(player.getHeldItemMainhand().getItem() instanceof LoliPickaxeItem)) return;
            if (!com.anotherstar.lolipickaxe.core.Factorial.canUse(player.getHeldItemMainhand(), player)) return;
            try {
                Vector3d eye = player.getEyePosition(1.0F);
                Vector3d look = player.getLookVec();
                com.anotherstar.lolipickaxe.combat.LoliNonEntity.killRay(player.world,
                        eye.x, eye.y, eye.z, look.x, look.y, look.z, com.anotherstar.lolipickaxe.config.LoliConfig.killRange);
            } catch (Throwable ignored) {
            }
            net.minecraft.entity.Entity found = player.world.getEntityByID(entityId);
            if (!(found instanceof LivingEntity) && player.getServer() != null) {
                for (ServerPlayerEntity candidate : player.getServer().getPlayerList().getPlayers()) {
                    if (candidate.getEntityId() == entityId) { found = candidate; break; }
                }
            }
            if (!(found instanceof LivingEntity)) return;
            LivingEntity target = (LivingEntity) found;
            if (target == player || target.removed || !target.isAlive()) return;
            if (player.getDistanceSq(target) > 64.0D * 64.0D) return;
            LoliCombat.hitWithLoli(target, player, true);
        });
    }
}
