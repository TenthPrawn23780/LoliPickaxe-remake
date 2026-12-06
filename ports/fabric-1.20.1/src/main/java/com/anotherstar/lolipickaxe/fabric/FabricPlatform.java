package com.anotherstar.lolipickaxe.fabric;

import com.anotherstar.lolipickaxe.api.Platform;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;

/** Fabric 平台实现：路径与模组探测，语义与 Forge 实现一致。 */
public final class FabricPlatform implements Platform {

    public static final FabricPlatform INSTANCE = new FabricPlatform();

    private FabricPlatform() {}

    @Override public Path configDir() { return FabricLoader.getInstance().getConfigDir(); }
    @Override public Path gameDir() { return FabricLoader.getInstance().getGameDir(); }

    @Override
    public boolean isModLoaded(String modId) {
        if (modId == null || modId.isEmpty()) return false;
        try {
            return FabricLoader.getInstance().isModLoaded(modId);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public void info(String message, Object... args) {
        com.anotherstar.lolipickaxe.fabric.LoliPickaxeFabric.LOGGER.info(message, args);
    }

    @Override
    public void warn(String message, Object... args) {
        com.anotherstar.lolipickaxe.fabric.LoliPickaxeFabric.LOGGER.warn(message, args);
    }
}
