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

    public UltimateAttackPacket() {}
    public UltimateAttackPacket(FriendlyByteBuf buf) {}

    public void encode(FriendlyByteBuf buf) {}

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            boolean hasUltimate = false;
            for (var stack : com.anotherstar.lolipickaxe.event.HeldLoliEvents.findUsablePickaxes(player)) {
                if (stack.getItem() instanceof LoliPickaxeItem
                        && com.anotherstar.lolipickaxe.core.Factorial.canUse(stack, player)) {
                    hasUltimate = true;
                    break;
                }
            }
            if (!hasUltimate) return;
            Vec3 eye = player.getEyePosition();
            Vec3 end = eye.add(player.getViewVector(1.0F).scale(64.0D));
            AABB box = new AABB(eye, end).inflate(2.0D);
            java.util.List<LivingEntity> hits = new java.util.ArrayList<>();
            for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, box)) {
                if (target == player || target.isRemoved() || !target.isAlive()) continue;
                if (target.getBoundingBox().inflate(0.3D).clip(eye, end).isEmpty()) continue;
                hits.add(target);
            }
            hits.sort(java.util.Comparator.comparingDouble(player::distanceToSqr));
            // 范围完全体：视线锥体内的目标一起进入击杀账本，最多 8 个，避免卡顿。
            for (int i = 0; i < Math.min(8, hits.size()); i++) {
                LoliCombat.hitWithLoli(hits.get(i), player, true);
            }
        });
    }
}
