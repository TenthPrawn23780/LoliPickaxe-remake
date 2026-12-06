package com.anotherstar.lolipickaxe.fabric;

import com.anotherstar.lolipickaxe.api.PacketContext;
import net.minecraft.server.level.ServerPlayer;

/** Fabric 网络包上下文适配：把 Fabric 的 receiver 参数包装成跨平台 PacketContext。 */
public final class FabricPacketContext implements PacketContext {

    private final ServerPlayer player;
    private final boolean serverSide;

    private FabricPacketContext(ServerPlayer player, boolean serverSide) {
        this.player = player;
        this.serverSide = serverSide;
    }

    /** 服务端收到包：由 ServerPlayNetworking receiver 调用。 */
    public static PacketContext server(ServerPlayer player) {
        return new FabricPacketContext(player, true);
    }

    /** 客户端收到包：没有玩家上下文。 */
    public static PacketContext client() {
        return new FabricPacketContext(null, false);
    }

    @Override public ServerPlayer player() { return player; }
    @Override public boolean serverSide() { return serverSide; }
    @Override public void enqueueWork(Runnable work) { work.run(); }
    @Override public void setHandled() { /* Fabric 无需显式标记 */ }
}
