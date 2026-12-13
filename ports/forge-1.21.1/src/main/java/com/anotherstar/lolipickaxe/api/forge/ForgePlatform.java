package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.api.Platform;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Path;

/** 1.20.1 Forge 平台实现。 */
public final class ForgePlatform implements Platform {

    public static final ForgePlatform INSTANCE = new ForgePlatform();

    private ForgePlatform() {}

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public Path gameDir() {
        return FMLPaths.GAMEDIR.get();
    }

    @Override
    public boolean isModLoaded(String modId) {
        if (modId == null || modId.isEmpty()) return false;
        try {
            return ModList.get().isLoaded(modId);
        } catch (Throwable ignored) {
            // 构造早期 ModList 还没准备好，按未加载处理，绝不抛出。
            return false;
        }
    }

    @Override
    public void info(String message, Object... args) {
        LoliPickaxe.LOGGER.info(message, args);
    }

    @Override
    public void warn(String message, Object... args) {
        LoliPickaxe.LOGGER.warn(message, args);
    }

    @Override
    public Path worldDir() {
        try {
            net.minecraft.server.MinecraftServer server =
                    net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
            if (server == null) return null;
            return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
