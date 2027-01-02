package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

public final class KillFacingPacket {
    public KillFacingPacket() {}
    public KillFacingPacket(PacketBuffer buf) {}
    public void encode(PacketBuffer buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (!(player.getHeldItemMainhand().getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)) return;
            Vector3d eye = player.getEyePosition(1.0F);
            Vector3d look = player.getLookVec();
            Vector3d end = eye.add(look.scale(LoliConfig.killRange));
            Entity best = null;
            double bestDist = Double.MAX_VALUE;
            for (LivingEntity e : player.world.getEntitiesWithinAABB(LivingEntity.class,
                    new AxisAlignedBB(eye, end).grow(1.0D), e -> e != player)) {
                if (e.getBoundingBox().grow(0.3D).rayTrace(eye, end).isPresent()) {
                    double d = e.getDistanceSq(player);
                    if (d < bestDist) { bestDist = d; best = e; }
                }
            }
            if (best != null) {
                com.anotherstar.lolipickaxe.combat.LoliCombat.forceKill((LivingEntity) best,
                        net.minecraft.util.DamageSource.causePlayerDamage(player));
            }
            try {
                com.anotherstar.lolipickaxe.combat.LoliNonEntity.killRay(player.world,
                        eye.x, eye.y, eye.z, look.x, look.y, look.z, LoliConfig.killRange);
            } catch (Throwable ignored) {
            }
        });
    }
}
