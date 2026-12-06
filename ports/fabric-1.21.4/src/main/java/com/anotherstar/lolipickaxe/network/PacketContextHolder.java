package com.anotherstar.lolipickaxe.network;

import com.anotherstar.lolipickaxe.api.PacketContext;
import net.minecraft.server.level.ServerPlayer;

/**
 * 把 Fabric 1.21 payload receiver 的上下文适配成跨平台 {@link PacketContext}。
 *
 * <p>与 NeoForge 版 PacketContextHolder 同构：包类只依赖 PacketContext 接口，
 * 平台差异全部收敛在这里。服务端 receiver 已用 {@code player.server.execute(...)}
 * 切回主线程，因此 {@link #enqueueWork(Runnable)} 直接执行即可；
 * 客户端侧没有 ServerPlayer，player() 返回 null（与旧 FabricPacketContext.client() 一致）。</p>
 */
public final class PacketContextHolder implements PacketContext {

    private final ServerPlayer player;
    private final boolean serverSide;

    private PacketContextHolder(ServerPlayer player, boolean serverSide) {
        this.player = player;
        this.serverSide = serverSide;
    }

    /** 服务端收到包：由 ServerPlayNetworking receiver 调用。 */
    public static PacketContext server(ServerPlayer player) {
        return new PacketContextHolder(player, true);
    }

    /** 客户端收到包：没有玩家上下文。 */
    public static PacketContext client() {
        return new PacketContextHolder(null, false);
    }

    @Override public ServerPlayer player() { return player; }
    @Override public boolean serverSide() { return serverSide; }
    @Override public void enqueueWork(Runnable work) {
        if (serverSide) {
            // 服务端 receiver 已执行 player.server.execute(...)，此处已是主线程。
            work.run();
        } else {
            // 客户端 receiver 运行在 Netty 网络线程，必须切回渲染主线程。
            // 用嵌套类延迟加载，避免专用服务端加载 net.minecraft.client.Minecraft。
            ClientDispatch.run(work);
        }
    }
    @Override public void setHandled() { /* Fabric 1.21 无独立 setHandled，框架自动标记完成 */ }

    /** 仅在客户端被首次调用时加载，专用服务端不会触碰此类。 */
    private static final class ClientDispatch {
        static void run(Runnable work) {
            net.minecraft.client.Minecraft.getInstance().execute(work);
        }
    }
}
