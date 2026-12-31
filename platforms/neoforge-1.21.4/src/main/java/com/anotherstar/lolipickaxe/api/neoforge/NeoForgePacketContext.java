package com.anotherstar.lolipickaxe.api.neoforge;

import com.anotherstar.lolipickaxe.api.PacketContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 把 NeoForge 1.21.1 的 {@link IPayloadContext} 适配成跨平台 {@link PacketContext}。
 *
 * <p>NeoForge 的上下文只有 {@code player()} / {@code enqueueWork()}，没有方向与
 * 「已处理」标记：方向按发送方是不是服务端玩家判断，处理标记由 NeoForge 在
 * handler 返回后自动完成，这里用幂等标志位记录，避免空实现。</p>
 */
public final class NeoForgePacketContext implements PacketContext {

    private final IPayloadContext delegate;
    private boolean handled;

    private NeoForgePacketContext(IPayloadContext delegate) {
        this.delegate = delegate;
    }

    /** 包注册处调用：把 IPayloadContext 包装成 PacketContext。 */
    public static PacketContext of(IPayloadContext delegate) {
        return new NeoForgePacketContext(delegate);
    }

    @Override
    public ServerPlayer player() {
        Player player = delegate.player();
        return player instanceof ServerPlayer serverPlayer ? serverPlayer : null;
    }

    /** 发送方是服务端玩家即视为服务端接收（client -> server）。 */
    @Override
    public boolean serverSide() {
        return delegate.player() instanceof ServerPlayer;
    }

    @Override
    public void enqueueWork(Runnable work) {
        delegate.enqueueWork(work);
    }

    /**
     * NeoForge 在 handler 正常返回后即视为处理完成，没有显式的 setPacketHandled；
     * 这里记录幂等标志，重复调用不会产生副作用。
     */
    @Override
    public void setHandled() {
        handled = true;
    }

    /** 本次包是否已被标记处理（诊断用）。 */
    public boolean isHandled() {
        return handled;
    }
}
