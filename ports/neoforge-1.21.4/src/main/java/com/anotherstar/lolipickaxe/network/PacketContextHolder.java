package com.anotherstar.lolipickaxe.network;

import com.anotherstar.lolipickaxe.api.PacketContext;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 把 NeoForge 1.21.1 的 {@link IPayloadContext} 适配成跨平台 {@link PacketContext}。
 *
 * <p>与 Forge 的 CustomPayloadEvent.Context 不同：
 * - {@code IPayloadContext.player()} 返回 {@code Player}，服务端收到的包强转为 ServerPlayer；
 * - 没有 setHandled()，封包处理由 NeoForge 自动标记完成，这里做 no-op；
 * - enqueueWork 返回 CompletableFuture，语义一致。</p>
 */
public final class PacketContextHolder implements PacketContext {

    private final IPayloadContext delegate;

    private PacketContextHolder(IPayloadContext delegate) {
        this.delegate = delegate;
    }

    /** 包注册处调用：把 IPayloadContext 包装成 PacketContext。 */
    public static PacketContext of(IPayloadContext delegate) {
        return new PacketContextHolder(delegate);
    }

    @Override
    public ServerPlayer player() {
        return delegate.player() instanceof ServerPlayer server ? server : null;
    }

    @Override
    public boolean serverSide() {
        return delegate.flow() == net.minecraft.network.protocol.PacketFlow.SERVERBOUND;
    }

    @Override
    public void enqueueWork(Runnable work) {
        delegate.enqueueWork(work);
    }

    @Override
    public void setHandled() {
        // NeoForge 的 IPayloadContext 没有独立的 setHandled；expire 由框架推进。
    }
}
