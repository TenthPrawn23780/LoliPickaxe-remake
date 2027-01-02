package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.VirtualEngine;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.IPacket;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.ServerPlayNetHandler;
import net.minecraft.network.play.server.SDestroyEntitiesPacket;
import net.minecraft.network.play.server.SDisconnectPacket;
import net.minecraft.network.play.server.SEntityStatusPacket;
import net.minecraft.network.play.server.SUpdateHealthPacket;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 包层过滤：只处理“受保护玩家自己”的移除包与血量包。
 *
 * <p>1.16.5 的服务端连接处理器是 {@code ServerPlayNetHandler}，
 * 发包入口是 {@code sendPacket(IPacket)}，连接字段叫 {@code networkManager}。
 * 血量包 / 销毁实体包 / 实体事件包分别是
 * {@code SUpdateHealthPacket} / {@code SDestroyEntitiesPacket} / {@code SEntityStatusPacket}。</p>
 *
 * <p>过滤逻辑运行在网络线程，因此只读 {@link VirtualEngine} 的布尔快照，
 * 不访问背包、饰品、实体列表或任何可能加锁的对象。</p>
 */
@Mixin(ServerPlayNetHandler.class)
public abstract class ServerPacketFilterMixin {

    // 1.16.5 MCP 里这个字段叫 netManager（1.20 才是 networkManager）。
    @Shadow @Final private NetworkManager netManager;
    @Shadow public ServerPlayerEntity player;

    @Inject(method = "sendPacket(Lnet/minecraft/network/IPacket;)V", at = @At("HEAD"), cancellable = true)
    private void loli$filterPacket(IPacket<?> packet, CallbackInfo ci) {
        ServerPlayerEntity receiver = this.player;
        if (receiver == null) return;
        if (!VirtualEngine.serverProtected(receiver.getUniqueID())) return;
        if (packet instanceof SDisconnectPacket) {
            com.anotherstar.lolipickaxe.combat.LoliLog.log("packetFilter", "disconnect");
            ci.cancel();
            return;
        }

        if (packet instanceof SUpdateHealthPacket) {
            SUpdateHealthPacket health = (SUpdateHealthPacket) packet;
            // 受保护玩家的血量恒定满值，直接改写，避免客户端出现空血条。
            com.anotherstar.lolipickaxe.combat.LoliLog.log("packetFilter", "setHealth");
            ci.cancel();
            // 最大生命可能被外部改小，这里给一个下限，避免把空血条发给客户端。
            this.netManager.sendPacket(new SUpdateHealthPacket(
                    Math.max(20.0F, receiver.getMaxHealth()),
                    health.getFoodLevel(), health.getSaturationLevel()));
            return;
        }
        // 受保护玩家自己的死亡/受伤实体事件同样拦掉（只比较 id，不查实体）。
        if (packet instanceof SEntityStatusPacket) {
            int id = com.anotherstar.lolipickaxe.util.PacketFields.entityEventId(packet);
            if (id == receiver.getEntityId()) {
                com.anotherstar.lolipickaxe.combat.LoliLog.log("packetFilter", "entityEvent self");
                ci.cancel();
            }
            return;
        }
        if (packet instanceof SDestroyEntitiesPacket) {
            SDestroyEntitiesPacket remove = (SDestroyEntitiesPacket) packet;
            int[] ids = remove.getEntityIDs();
            int selfId = receiver.getEntityId();
            int[] kept = new int[ids.length];
            int count = 0;
            boolean filtered = false;
            for (int id : ids) {
                if (id == selfId) {
                    filtered = true;
                    continue;
                }
                kept[count++] = id;
            }
            if (filtered) {
                com.anotherstar.lolipickaxe.combat.LoliLog.log("packetFilter", "removeEntities self");
                ci.cancel();
                if (count > 0) {
                    int[] result = new int[count];
                    System.arraycopy(kept, 0, result, 0, count);
                    this.netManager.sendPacket(new SDestroyEntitiesPacket(result));
                }
            }
        }
    }
}
