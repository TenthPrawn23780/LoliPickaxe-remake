package com.anotherstar.lolipickaxe.api.neoforge;

import com.anotherstar.lolipickaxe.api.PacketContext;
import net.neoforged.neoforge.network.handling.IPayloadHandler;

import java.util.function.BiConsumer;

/**
 * 把「跨平台 handler」适配成 NeoForge 期望的 {@link IPayloadHandler}。
 *
 * <p>包类的 handle 是实例方法 {@code void handle(PacketContext)}，方法引用形态
 * 等价于 {@code BiConsumer<T, PacketContext>}；这里转成
 * {@code BiConsumer<T, IPayloadContext>} 再交给 registrar。</p>
 */
public final class NeoForgePacketAdaptor {

    private NeoForgePacketAdaptor() {}

    public static <T extends net.minecraft.network.protocol.common.custom.CustomPacketPayload>
            IPayloadHandler<T> adapt(BiConsumer<T, PacketContext> handler) {
        return (payload, context) -> handler.accept(payload, NeoForgePacketContext.of(context));
    }
}
