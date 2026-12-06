package com.anotherstar.lolipickaxe.api;

/**
 * 所有网络包实现本接口，序列化用原版 PacketBuffer（1.16.5 MCP 映射，
 * 等价于新版本 FriendlyByteBuf），只有 handle 的上下文被抽象成 {@link PacketContext}。
 *
 * @param <T> 包自身类型，用于链式注册
 */
public interface PacketHandler<T extends PacketHandler<T>> {

    void encode(net.minecraft.network.PacketBuffer buf);

    void handle(PacketContext ctx);
}
