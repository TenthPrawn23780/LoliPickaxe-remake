package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.api.PacketContext;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraftforge.fml.network.NetworkEvent;

import java.util.function.Supplier;

/** 把 Forge 的 NetworkEvent.Context 适配成跨平台 PacketContext。 */
public final class ForgePacketContext implements PacketContext {

    private final NetworkEvent.Context delegate;

    private ForgePacketContext(NetworkEvent.Context delegate) {
        this.delegate = delegate;
    }

    /** 包注册处调用：把 Supplier 转成 PacketContext。 */
    public static PacketContext of(Supplier<NetworkEvent.Context> supplier) {
        return new ForgePacketContext(supplier.get());
    }

    @Override
    public ServerPlayerEntity player() {
        return delegate.getSender();
    }

    @Override
    public boolean serverSide() {
        return delegate.getDirection().getReceptionSide().isServer();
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
