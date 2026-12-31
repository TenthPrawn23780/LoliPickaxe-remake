package com.anotherstar.lolipickaxe.fabric;

import com.anotherstar.lolipickaxe.api.Platform;
import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;

/** Fabric 平台实现。 */
public final class FabricPlatform implements Platform {

    public static final FabricPlatform INSTANCE = new FabricPlatform();

    private FabricPlatform() {}

    @Override public Path configDir() { return FabricLoader.getInstance().getConfigDir(); }
    @Override public Path gameDir() { return FabricLoader.getInstance().getGameDir(); }
    @Override public boolean isModLoaded(String id) {
        if (id == null || id.isEmpty()) return false;
        try { return FabricLoader.getInstance().isModLoaded(id); }
        catch (Throwable ignored) { return false; }
    }
    @Override public void info(String m, Object... a) { LoliPickaxe.LOGGER.info(m, a); }
    @Override public void warn(String m, Object... a) { LoliPickaxe.LOGGER.warn(m, a); }

    private static volatile net.minecraft.server.MinecraftServer server;

    /** 由 FabricEvents 在服务端启动/停止时维护，供存档目录使用。 */
    public static void setServer(net.minecraft.server.MinecraftServer value) {
        server = value;
    }

    @Override
    public Path worldDir() {
        try {
            net.minecraft.server.MinecraftServer current = server;
            if (current == null) return null;
            return current.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
