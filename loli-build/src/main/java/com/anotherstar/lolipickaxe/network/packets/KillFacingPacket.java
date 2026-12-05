package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import java.util.function.Supplier;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class KillFacingPacket {
    public KillFacingPacket() {}
    public KillFacingPacket(FriendlyByteBuf buf) {}
    public void encode(FriendlyByteBuf buf) {}
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            if (!(player.getMainHandItem().getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)) return;
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle();
            Vec3 end = eye.add(look.scale(LoliConfig.killRange));
            Entity best = null;
            double bestDist = Double.MAX_VALUE;
            for (LivingEntity e : player.level().getEntitiesOfClass(LivingEntity.class,
                    new AABB(eye, end).inflate(1.0D), e -> e != player)) {
                if (e.getBoundingBox().inflate(0.3D).clip(eye, end).isPresent()) {
                    double d = e.distanceToSqr(player);
                    if (d < bestDist) { bestDist = d; best = e; }
                }
            }
            if (best != null) {
                com.anotherstar.lolipickaxe.combat.LoliCombat.forceKill((LivingEntity) best,
                        player.damageSources().playerAttack(player));
            }
        });
    }
}
