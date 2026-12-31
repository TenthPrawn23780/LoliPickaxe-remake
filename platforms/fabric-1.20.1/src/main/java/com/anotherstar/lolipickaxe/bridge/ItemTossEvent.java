package com.anotherstar.lolipickaxe.bridge;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

/** 玩家丢出物品（取消后由处理器自行把物品放回）。 */
public class ItemTossEvent extends Event {

    private final Player player;
    private final ItemEntity entity;

    public ItemTossEvent(Player player, ItemEntity entity) {
        this.player = player;
        this.entity = entity;
    }

    public Player getPlayer() { return player; }
    public ItemEntity getEntity() { return entity; }
}
