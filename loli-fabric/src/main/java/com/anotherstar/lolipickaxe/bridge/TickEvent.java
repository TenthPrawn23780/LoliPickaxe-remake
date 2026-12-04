package com.anotherstar.lolipickaxe.bridge;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Tick 事件，字段名与 Forge 保持一致（phase / level / player）。 */
public abstract class TickEvent extends Event {

    public enum Phase { START, END }

    public final Phase phase;

    protected TickEvent(Phase phase) { this.phase = phase; }

    public static class ServerTickEvent extends TickEvent {
        public ServerTickEvent(Phase phase) { super(phase); }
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
