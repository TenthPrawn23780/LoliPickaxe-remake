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
import org.spongepowered.asm.mixin.Mixin;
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


    /**
     * connection 字段在 1.20.1/1.21.1/1.21.4 的 obf 名各不相同，refmap 又不生成该
     * @Shadow 字段的映射，因此统一用反射按类型查找并缓存，避免跨版本 refmap 错乱。
     * 只在受保护玩家的包过滤路径调用，不是每 tick 热路径。
     */
    private static java.lang.reflect.Field connectionField;
    private Connection connectionOf(ServerCommonPacketListenerImpl self) {
        if (connectionField == null) {
            try {
                for (java.lang.reflect.Field f : ServerCommonPacketListenerImpl.class.getDeclaredFields()) {
                    if (f.getType() == Connection.class) {
                        f.setAccessible(true);
                        connectionField = f;
                        break;
                    }
                }
            } catch (Throwable ignored) { }
        }
        if (connectionField == null) return null;
        try { return (Connection) connectionField.get(self); }
        catch (IllegalAccessException e) { return null; }
    }

    // 1.21.x 的 send/connection 声明在父类 ServerCommonPacketListenerImpl，
    // 必须注入父类（注入子类 ServerGamePacketListenerImpl 会找不到目标直接崩溃）。
    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;)V",
            at = @At("HEAD"), cancellable = true)
    private void loli$filterPacket(Packet<?> packet, PacketSendListener listener, CallbackInfo ci) {
        ServerCommonPacketListenerImpl self = (ServerCommonPacketListenerImpl) (Object) this;
        if (!(self instanceof ServerGamePacketListenerImpl game)) return;
        ServerPlayer receiver = game.player;
        if (receiver == null) return;
        // 先做 O(1) 的受保护判定；普通玩家的每个出站包都不再走反射取 connection。
        if (!VirtualEngine.serverProtected(receiver.getUUID())) return;
        if (packet.getClass().getSimpleName().toLowerCase(java.util.Locale.ROOT).contains("disconnect")) {
            ci.cancel();
            return;
        }
        Connection connection = connectionOf(self);
        if (connection == null) return;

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
            if (kill.playerId() == receiver.getId()) { ci.cancel(); return; }
            return;
        }
        // 受保护玩家自己的死亡/受伤实体事件同样拦掉（只比较 id，不查实体）。
        if (packet instanceof ClientboundEntityEventPacket event) {
            int id = ((com.anotherstar.lolipickaxe.mixin.EntityEventPacketAccessor) event).loli$entityId();
            if (id == receiver.getId()) { ci.cancel(); return; }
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
                if (!kept.isEmpty()) connection.send(new ClientboundRemoveEntitiesPacket(kept));
                ci.cancel();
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
