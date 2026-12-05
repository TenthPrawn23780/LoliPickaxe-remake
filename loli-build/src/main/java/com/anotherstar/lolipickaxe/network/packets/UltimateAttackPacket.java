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
            if (!(player.getMainHandItem().getItem() instanceof LoliPickaxeItem)) return;
            if (!com.anotherstar.lolipickaxe.core.Factorial.canUse(player.getMainHandItem(), player)) return;
            Vec3 eye = player.getEyePosition();
            Vec3 end = eye.add(player.getViewVector(1.0F).scale(64.0D));
            AABB box = new AABB(eye, end).inflate(2.0D);
            LivingEntity best = null;
            double bestDist = Double.MAX_VALUE;
            for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, box)) {
                if (target == player || target.isRemoved() || !target.isAlive()) continue;
                if (target.getBoundingBox().inflate(0.3D).clip(eye, end).isEmpty()) continue;
                double d = target.distanceToSqr(player);
                if (d < bestDist) { bestDist = d; best = target; }
            }
            if (best != null) LoliCombat.hitWithLoli(best, player, true);
        });
    }
}
