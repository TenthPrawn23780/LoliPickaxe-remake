package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.api.PacketContext;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.function.BiConsumer;

/**
 * 兼容保留类：把跨平台 handler 适配为 NeoForge IPayloadHandler 使用的 BiConsumer。
 *
 * <p>实际注册见 {@code com.anotherstar.lolipickaxe.network.ModNetwork#handler}；
 * 本类保留文件名，方便旧调用点平滑迁移。</p>
 */
public final class ForgePacketAdaptor {

    private ForgePacketAdaptor() {}

    public static <T> BiConsumer<T, IPayloadContext> adapt(
            BiConsumer<T, PacketContext> handler) {
        return (packet, ctx) -> handler.accept(packet, ForgePacketContext.of(ctx));
    }
}
