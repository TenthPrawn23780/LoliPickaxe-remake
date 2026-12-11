package com.anotherstar.lolipickaxe.network;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.network.NetworkRegistry;
import net.minecraftforge.fml.network.simple.SimpleChannel;

/**
 * 网络通道（1.16.5）。
 *
 * <p>1.16.5 用 {@link SimpleChannel} + {@code registerMessage}，协议版本固定 "1"。
 * 包体按 {@code ports/PACKET-IDS.md} 的顺序逐个注册，id 一旦发布不得变动。</p>
 */
public final class ModNetwork {

    private static final String PROTOCOL = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(LoliPickaxe.MODID, "main"),
            new java.util.function.Supplier<String>() {
                @Override public String get() { return PROTOCOL; }
            },
            PROTOCOL::equals,
            PROTOCOL::equals);

    /** 已注册的包数量，用于自检与日志。 */
    private static int registered;

    private ModNetwork() {}

    /** 在 FMLCommonSetupEvent 里调用；31 个包按 PACKET-IDS.md 顺序注册。 */
    public static void register() {
        if (registered > 0) return;
        com.anotherstar.lolipickaxe.network.packets.PacketRegistry.registerAll(CHANNEL);
        registered = com.anotherstar.lolipickaxe.network.packets.PacketRegistry.count();
        LoliPickaxe.LOGGER.info("[LoliPickaxe] 已注册 {} 个网络包", registered);
    }

    public static int registeredCount() { return registered; }
}
