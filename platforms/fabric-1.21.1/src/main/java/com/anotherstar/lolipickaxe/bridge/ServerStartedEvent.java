package com.anotherstar.lolipickaxe.bridge;

import net.minecraft.server.MinecraftServer;

/** 服务端启动完成事件（对齐 Forge ServerStartedEvent）。 */
public final class ServerStartedEvent extends Event {

    private final MinecraftServer server;

    public ServerStartedEvent(MinecraftServer server) { this.server = server; }

    public MinecraftServer getServer() { return server; }
}
