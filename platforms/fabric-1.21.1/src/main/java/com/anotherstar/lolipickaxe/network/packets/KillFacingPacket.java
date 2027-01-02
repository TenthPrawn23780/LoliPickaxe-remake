package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import net.minecraft.network.FriendlyByteBuf;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class KillFacingPacket implements CustomPacketPayload {

    /** 包 id：KillFacingPacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<KillFacingPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p22"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, KillFacingPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), KillFacingPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static KillFacingPacket decode(RegistryFriendlyByteBuf buf) { return new KillFacingPacket(buf); }

    public KillFacingPacket() {}
    public KillFacingPacket(FriendlyByteBuf buf) {}
    public void encode(FriendlyByteBuf buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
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
            try {
                com.anotherstar.lolipickaxe.combat.LoliNonEntity.killRay(player.level(),
                        eye.x, eye.y, eye.z, look.x, look.y, look.z, LoliConfig.killRange);
            } catch (Throwable ignored) {
            }
        });
    }
}
