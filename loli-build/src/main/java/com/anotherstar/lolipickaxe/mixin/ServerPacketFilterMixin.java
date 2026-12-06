package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import com.anotherstar.lolipickaxe.combat.Protection;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 包层过滤：受保护玩家/萝莉的“移除实体、死亡、血量归零”包不发给客户端。
 * 只对受保护目标生效；其他玩家/实体完全放行。
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerPacketFilterMixin {

    @Shadow @Final private Connection connection;

    private static final ThreadLocal<Boolean> LOLI_FILTERING = ThreadLocal.withInitial(() -> false);

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;)V", at = @At("HEAD"), cancellable = true)
    private void loli$filterPacketWithListener(Packet<?> packet, PacketSendListener listener, CallbackInfo ci) {
        loli$filterPacket(packet, ci);
    }

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), cancellable = true)
    private void loli$filterPacket(Packet<?> packet, CallbackInfo ci) {
        if (LOLI_FILTERING.get()) return;
        ServerGamePacketListenerImpl self = (ServerGamePacketListenerImpl) (Object) this;
        ServerPlayer receiver = self.player;
        if (receiver == null || receiver.level().isClientSide()) return;

        if (packet instanceof ClientboundSetHealthPacket health && Protection.isProtected(receiver)) {
            ci.cancel();
            sendReplacement(new ClientboundSetHealthPacket(receiver.getMaxHealth(),
                    health.getFood(), health.getSaturation()));
            return;
        }
        if (packet instanceof ClientboundPlayerCombatKillPacket kill) {
            ServerPlayer target = receiver.getServer().getPlayerList().getPlayers().stream()
                    .filter(p -> p.getId() == kill.getPlayerId()).findFirst().orElse(null);
            if (target != null && Protection.isProtected(target)) {
                ci.cancel();
                return;
            }
        }
        if (packet instanceof ClientboundEntityEventPacket event) {
            Entity entity = event.getEntity(receiver.level());
            if (entity instanceof LivingEntity living && Protection.isProtected(living)) {
                ci.cancel();
                return;
            }
        }
        if (packet instanceof ClientboundRemoveEntitiesPacket remove) {
            IntList kept = new IntArrayList();
            boolean filtered = false;
            for (int id : remove.getEntityIds()) {
                Entity entity = receiver.level().getEntity(id);
                if (entity == null) {
                    ServerPlayer target = receiver.getServer().getPlayerList().getPlayers().stream()
                            .filter(p -> p.getId() == id).findFirst().orElse(null);
                    entity = target;
                }
                if (entity instanceof LivingEntity living && Protection.isProtected(living)) {
                    filtered = true;
                    continue;
                }
                kept.add(id);
            }
            if (filtered) {
                ci.cancel();
                if (!kept.isEmpty()) sendReplacement(new ClientboundRemoveEntitiesPacket(kept));
            }
        }
    }

    private void sendReplacement(Packet<?> packet) {
        boolean previous = LOLI_FILTERING.get();
        LOLI_FILTERING.set(true);
        try {
            connection.send(packet);
        } finally {
            LOLI_FILTERING.set(previous);
        }
    }
}
