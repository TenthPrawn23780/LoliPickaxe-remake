package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.api.PacketContext;
import com.anotherstar.lolipickaxe.network.PacketContextHolder;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 兼容保留类：把 NeoForge 1.21.1 的 {@link IPayloadContext} 适配成跨平台 {@link PacketContext}。
 *
 * <p>实际实现见 {@link PacketContextHolder}；本类保留原名以便旧调用点平滑迁移。</p>
 */
public final class ForgePacketContext implements PacketContext {

    private final PacketContext delegate;

    private ForgePacketContext(IPayloadContext delegate) {
        this.delegate = PacketContextHolder.of(delegate);
    }

    public static PacketContext of(IPayloadContext delegate) {
        return new ForgePacketContext(delegate);
    }

    @Override public ServerPlayer player() { return delegate.player(); }
    @Override public boolean serverSide() { return delegate.serverSide(); }
    @Override public void enqueueWork(Runnable work) { delegate.enqueueWork(work); }
    @Override public void setHandled() { delegate.setHandled(); }
}
