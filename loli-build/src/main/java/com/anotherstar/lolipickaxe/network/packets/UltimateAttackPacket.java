package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 完全体左键：服务端按视线锥体选目标，客户端看不到实体也能攻击。 */
public final class UltimateAttackPacket {

    private int entityId = -1;

    public UltimateAttackPacket() {}
    public UltimateAttackPacket(int entityId) { this.entityId = entityId; }
    public UltimateAttackPacket(FriendlyByteBuf buf) { this.entityId = buf.readVarInt(); }

    public void encode(FriendlyByteBuf buf) { buf.writeVarInt(entityId); }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            // 只认主手氪金萝莉；被缴械/背包里的不触发。
            if (!(player.getMainHandItem().getItem() instanceof LoliPickaxeItem)) return;
            if (!com.anotherstar.lolipickaxe.core.Factorial.canUse(player.getMainHandItem(), player)) return;
            net.minecraft.world.entity.Entity found = player.level().getEntity(entityId);
            if (!(found instanceof LivingEntity) && player.getServer() != null) {
                for (var candidate : player.getServer().getPlayerList().getPlayers()) {
                    if (candidate.getId() == entityId) { found = candidate; break; }
                }
            }
            if (!(found instanceof LivingEntity target)) return;
            if (target == player || target.isRemoved() || !target.isAlive()) return;
            if (player.distanceToSqr(target) > 64.0D * 64.0D) return;
            LoliCombat.hitWithLoli(target, player, true);
        });
    }
}
