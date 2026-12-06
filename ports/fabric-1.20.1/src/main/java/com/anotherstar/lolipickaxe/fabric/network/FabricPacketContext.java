package com.anotherstar.lolipickaxe.fabric.network;

import com.anotherstar.lolipickaxe.api.PacketContext;
import net.minecraft.server.level.ServerPlayer;

/**
 * ⚠️ 占位设计文档，不是可编译代码。
 *
 * <p>Fabric 的 PacketContext 由 net.fabricmc.fabric.api.networking.v1.PacketContext
 * 提供（服务端是 ServerPlayNetworking.Context）。本文件的存在是为了记录
 * 需要实现的四个方法：player / serverSide / enqueueWork / setHandled。</p>
 *
 * <p>实现要点：
 * <pre>
 * public final class FabricServerPacketContext implements PacketContext {
 *     private final ServerPlayer player;
 *     private final net.minecraft.server.level.ServerLevel level;
 *     public ServerPlayer player() { return player; }
 *     public boolean serverSide() { return true; }
 *     public void enqueueWork(Runnable work) { level.getServer().execute(work); }
 *     public void setHandled() { } // Fabric 没有显式 handled 标记
 * }
 * </pre>
 * 由于本工程不引入 Forge 依赖，实际实现文件会在网络适配阶段替换本文件。</p>
 */
public interface FabricPacketContext extends PacketContext {

    /** Fabric 服务端包：由 ServerPlayNetworking 的 receiver 传入 player 与 level。 */
    static PacketContext server(ServerPlayer player) {
        return new PacketContext() {
            @Override public ServerPlayer player() { return player; }
            @Override public boolean serverSide() { return true; }
            @Override public void enqueueWork(Runnable work) { player.server.execute(work); }
            @Override public void setHandled() { /* Fabric 无需显式标记 */ }
        };
    }
}
