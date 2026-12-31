package com.anotherstar.lolipickaxe.api;

import net.minecraft.entity.player.ServerPlayerEntity;

/**
 * 网络包处理上下文的跨平台抽象。
 *
 * <p>Forge 是 {@code NetworkEvent.Context}，Fabric 是 {@code PacketContext}，
 * NeoForge 是 {@code IPayloadContext}。三者都提供同样的能力：
 * 拿到发送玩家、切回主线程执行、标记已处理。包类只依赖本接口，
 * 平台适配层负责把各自的上下文包装进来。</p>
 */
public interface PacketContext {

    /** 发送方；服务端收到的包一定有玩家，客户端收到的包可能为 null。 */
    ServerPlayerEntity player();

    /** 是否由服务端接收（client→server）。 */
    boolean serverSide();

    /** 切回主线程执行；各平台的调度时机不同，但语义一致。 */
    void enqueueWork(Runnable work);

    /** 标记该包已处理，防止平台重复分发。 */
    void setHandled();
}
