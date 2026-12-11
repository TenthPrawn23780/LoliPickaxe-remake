package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;

import java.util.List;

/** 处决准星对准的生物（最多到配置的 killRange）。 */
public final class KillFacingPacket {

    public KillFacingPacket() {}

    public KillFacingPacket(PacketBuffer buf) {}

    public void encode(PacketBuffer buf) {}

    public void handle(PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (!(player.getMainHandItem().getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)) {
                return;
            }
            Vector3d eye = player.getEyePosition(1.0F);
            Vector3d look = player.getLookAngle();
            Vector3d end = eye.add(look.scale(LoliConfig.killRange));
            Entity best = null;
            double bestDist = Double.MAX_VALUE;
            List<LivingEntity> candidates = player.level.getEntitiesOfClass(LivingEntity.class,
                    new AxisAlignedBB(eye, end).inflate(1.0D),
                    entity -> entity != player);
            for (LivingEntity entity : candidates) {
                if (entity.getBoundingBox().inflate(0.3D).clip(eye, end).isPresent()) {
                    double distance = entity.distanceToSqr(player);
                    if (distance < bestDist) {
                        bestDist = distance;
                        best = entity;
                    }
                }
            }
            if (best != null) {
                LoliCombat.forceKill((LivingEntity) best, DamageSource.playerAttack(player));
            }
        });
    }
}
