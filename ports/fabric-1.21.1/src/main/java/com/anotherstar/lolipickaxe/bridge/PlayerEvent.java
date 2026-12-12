package com.anotherstar.lolipickaxe.bridge;

import net.minecraft.world.entity.player.Player;

/** 玩家事件基类，嵌套类名与 Forge 一致。 */
public class PlayerEvent extends Event {

    private final Player entity;

    public PlayerEvent(Player entity) { this.entity = entity; }

    public Player getEntity() { return entity; }

    public static class PlayerLoggedInEvent extends PlayerEvent {
        public PlayerLoggedInEvent(Player player) { super(player); }
    }

    public static class PlayerLoggedOutEvent extends PlayerEvent {
        public PlayerLoggedOutEvent(Player player) { super(player); }
    }

    public static class PlayerRespawnEvent extends PlayerEvent {
        public PlayerRespawnEvent(Player player) { super(player); }
    }

    public static class PlayerChangedDimensionEvent extends PlayerEvent {
        public PlayerChangedDimensionEvent(Player player) { super(player); }
    }

    public static class Clone extends PlayerEvent {
        private final boolean wasDeath;
        public Clone(Player player, boolean wasDeath) { super(player); this.wasDeath = wasDeath; }
        public boolean isWasDeath() { return wasDeath; }
    }
}
