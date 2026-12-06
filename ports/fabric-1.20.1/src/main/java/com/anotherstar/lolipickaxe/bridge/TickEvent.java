package com.anotherstar.lolipickaxe.bridge;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Tick 事件，字段名与 Forge 保持一致（phase / level / player）。 */
public abstract class TickEvent extends Event {

    public enum Phase { START, END }

    public final Phase phase;

    protected TickEvent(Phase phase) { this.phase = phase; }

    public static class ServerTickEvent extends TickEvent {
        /** 为 null 时表示测试/无服务端上下文，处理器自行跳过。 */
        public final MinecraftServer server;

        public ServerTickEvent(Phase phase) { this(phase, null); }

        public ServerTickEvent(Phase phase, MinecraftServer server) {
            super(phase);
            this.server = server;
        }
    }

    public static class ClientTickEvent extends TickEvent {
        public ClientTickEvent(Phase phase) { super(phase); }
    }

    public static class LevelTickEvent extends TickEvent {
        public final Level level;
        public LevelTickEvent(Phase phase, Level level) { super(phase); this.level = level; }
    }

    public static class PlayerTickEvent extends TickEvent {
        public final Player player;
        public PlayerTickEvent(Phase phase, Player player) { super(phase); this.player = player; }
    }
}
