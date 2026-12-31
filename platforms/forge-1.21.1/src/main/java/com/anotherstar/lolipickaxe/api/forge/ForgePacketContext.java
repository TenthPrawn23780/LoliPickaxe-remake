package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.api.PacketContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.network.CustomPayloadEvent;

/**
 * 把 Forge 1.21.1 的 {@link CustomPayloadEvent.Context} 适配成跨平台 {@link PacketContext}。
 *
 * <p>1.21.1 起 {@code NetworkEvent.Context} 已被 {@code CustomPayloadEvent.Context} 取代，
 * 后者不再提供 getDirection()，改用 {@code isClientSide()} / {@code isServerSide()} 判断接收侧。</p>
 */
public final class ForgePacketContext implements PacketContext {

    private final CustomPayloadEvent.Context delegate;

    private ForgePacketContext(CustomPayloadEvent.Context delegate) {
        this.delegate = delegate;
    }

    /** 包注册处调用：把 CustomPayloadEvent.Context 包装成 PacketContext。 */
    public static PacketContext of(CustomPayloadEvent.Context delegate) {
        return new ForgePacketContext(delegate);
    }

    @Override
    public ServerPlayer player() {
        return delegate.getSender();
    }

    @Override
    public boolean serverSide() {
        return delegate.isServerSide();
    }

    @Override
    public void enqueueWork(Runnable work) {
        delegate.enqueueWork(work);
    }

    @Override
    public void setHandled() {
        delegate.setPacketHandled(true);
    }
}
