package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.api.PacketContext;
import net.minecraftforge.event.network.CustomPayloadEvent;

import java.util.function.BiConsumer;

/**
 * 把「跨平台 handler」适配成 Forge 1.21.1 SimpleChannel 期望的 BiConsumer 签名。
 *
 * <p>包类的 handle 是实例方法 {@code void handle(PacketContext)}，方法引用形态
 * 等价于 {@code BiConsumer<T, PacketContext>}。本适配器把它转成
 * {@code BiConsumer<T, CustomPayloadEvent.Context>}，直接交给 MessageBuilder.consumer()。</p>
 */
public final class ForgePacketAdaptor {

    private ForgePacketAdaptor() {}

    public static <T> BiConsumer<T, CustomPayloadEvent.Context> adapt(
            BiConsumer<T, PacketContext> handler) {
        return (packet, ctx) -> handler.accept(packet, ForgePacketContext.of(ctx));
    }
}
