package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;


/** 完全体左键：服务端按视线锥体选目标，客户端看不到实体也能攻击。 */
public final class UltimateAttackPacket implements CustomPacketPayload {

    /** 包 id：UltimateAttackPacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<UltimateAttackPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p15"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, UltimateAttackPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), UltimateAttackPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static UltimateAttackPacket decode(RegistryFriendlyByteBuf buf) { return new UltimateAttackPacket(buf); }


    private int entityId = -1;

    public UltimateAttackPacket() {}
    public UltimateAttackPacket(int entityId) { this.entityId = entityId; }
    public UltimateAttackPacket(FriendlyByteBuf buf) { this.entityId = buf.readVarInt(); }

    public void encode(FriendlyByteBuf buf) { buf.writeVarInt(entityId); }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 只认主手氪金萝莉；被缴械/背包里的不触发。
            if (!(player.getMainHandItem().getItem() instanceof LoliPickaxeItem)) return;
            if (!com.anotherstar.lolipickaxe.core.Factorial.canUse(player.getMainHandItem(), player)) return;
            try {
                net.minecraft.world.phys.Vec3 eye = player.getEyePosition();
                net.minecraft.world.phys.Vec3 look = player.getLookAngle();
                com.anotherstar.lolipickaxe.combat.LoliNonEntity.killRay(player.level(),
                        eye.x, eye.y, eye.z, look.x, look.y, look.z, com.anotherstar.lolipickaxe.config.LoliConfig.killRange);
            } catch (Throwable ignored) {
            }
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
