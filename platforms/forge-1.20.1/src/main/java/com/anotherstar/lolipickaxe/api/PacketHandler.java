package com.anotherstar.lolipickaxe.api;

/**
 * 所有网络包实现本接口，序列化用原版 FriendlyByteBuf（三平台完全一致），
 * 只有 handle 的上下文被抽象成 {@link PacketContext}。
 *
 * @param <T> 包自身类型，用于链式注册
 */
public interface PacketHandler<T extends PacketHandler<T>> {

    void encode(net.minecraft.network.FriendlyByteBuf buf);

    void handle(PacketContext ctx);
}
