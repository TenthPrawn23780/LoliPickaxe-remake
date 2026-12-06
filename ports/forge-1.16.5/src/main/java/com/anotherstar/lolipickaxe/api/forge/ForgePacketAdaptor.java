package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.api.PacketContext;
import net.minecraftforge.fml.network.NetworkEvent;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 把「跨平台 handler」适配成 Forge SimpleChannel 期望的 BiConsumer 签名。
 *
 * <p>包类的 handle 现在是实例方法 {@code void handle(PacketContext)}，
 * 方法引用形态是 {@code InstanceMethodReference<T>}（等价于 {@code BiConsumer<T, PacketContext>}）。
 * 本适配器把它转成 Forge 的 {@code BiConsumer<T, Supplier<NetworkEvent.Context>>}。</p>
 */
public final class ForgePacketAdaptor {

    private ForgePacketAdaptor() {}

    public static <T> BiConsumer<T, Supplier<NetworkEvent.Context>> adapt(
            BiConsumer<T, PacketContext> handler) {
        return (packet, ctx) -> handler.accept(packet, ForgePacketContext.of(ctx));
    }
}
