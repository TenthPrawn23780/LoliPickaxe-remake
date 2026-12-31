package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.VirtualEngine;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatKillPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 包层过滤：只处理“受保护玩家自己”的移除包与血量包。
 *
 * <p>过滤逻辑运行在网络线程，因此只读 {@link VirtualEngine} 的布尔快照，
 * 不访问背包、饰品、实体列表或任何可能加锁的对象。</p>
 */
@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class ServerPacketFilterMixin {

    @Shadow @Final private Connection connection;

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;)V",
            at = @At("HEAD"), cancellable = true)
    private void loli$filterPacket(Packet<?> packet, PacketSendListener listener, CallbackInfo ci) {
        // 1.21.x 的 send/connection 声明在父类 ServerCommonPacketListenerImpl，
        // 必须注入父类（注入子类 ServerGamePacketListenerImpl 会找不到目标直接崩溃）。
        ServerCommonPacketListenerImpl self = (ServerCommonPacketListenerImpl) (Object) this;
        if (!(self instanceof ServerGamePacketListenerImpl game)) return;
        ServerPlayer receiver = game.player;
        if (receiver == null) return;
        if (!VirtualEngine.serverProtected(receiver.getUUID())) return;
        if (packet.getClass().getSimpleName().toLowerCase(java.util.Locale.ROOT).contains("disconnect")) {
            ci.cancel();
            return;
        }

        if (packet instanceof ClientboundSetHealthPacket health) {
            // 受保护玩家的血量恒定满值，直接改写，避免客户端出现空血条。
            ci.cancel();
            // 最大生命可能被外部改小，这里给一个下限，避免把空血条发给客户端。
            connection.send(new ClientboundSetHealthPacket(
                    Math.max(20.0F, receiver.getMaxHealth()),
                    health.getFood(), health.getSaturation()));
            return;
        }
        // 受保护玩家不应收到自己的“战斗击杀”界面，否则客户端会进入死亡状态。
        if (packet instanceof ClientboundPlayerCombatKillPacket kill) {
            if (kill.playerId() == receiver.getId()) ci.cancel();
            return;
        }
        // 受保护玩家自己的死亡/受伤实体事件同样拦掉（只比较 id，不查实体）。
        if (packet instanceof ClientboundEntityEventPacket event) {
            int id = ((com.anotherstar.lolipickaxe.mixin.EntityEventPacketAccessor) event).loli$entityId();
            if (id == receiver.getId()) ci.cancel();
            return;
        }
        if (packet instanceof ClientboundRemoveEntitiesPacket remove) {
            IntList kept = new IntArrayList();
            boolean filtered = false;
            int selfId = receiver.getId();
            for (int id : remove.getEntityIds()) {
                if (id == selfId) {
                    filtered = true;
                    continue;
                }
                kept.add(id);
            }
            if (filtered) {
                ci.cancel();
                if (!kept.isEmpty()) connection.send(new ClientboundRemoveEntitiesPacket(kept));
            }
        }
    }

    @Inject(method = "handleChatCommand", at = @At("HEAD"), cancellable = true)
    private void loli$guardCommand(ServerboundChatCommandPacket packet, CallbackInfo ci) {
        ServerGamePacketListenerImpl self = (ServerGamePacketListenerImpl) (Object) this;
        ServerPlayer receiver = self.player;
        if (receiver == null || !VirtualEngine.serverProtected(receiver.getUUID())) return;
        String command = packet.command();
        if (command == null) return;
        String c = command.trim().toLowerCase(java.util.Locale.ROOT);
        if (c.startsWith("data ") || c.startsWith("tp ") || c.startsWith("teleport ")
                || c.startsWith("kill ") || c.startsWith("clear ")) {
            ci.cancel();
        }
    }

}
