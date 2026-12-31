package com.anotherstar.lolipickaxe.bridge;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

/** 玩家拾取掉落物（可取消）。 */
public class EntityItemPickupEvent extends Event {

    private final Player entity;
    private final ItemEntity item;

    public EntityItemPickupEvent(Player entity, ItemEntity item) {
        this.entity = entity;
        this.item = item;
    }

    public Player getEntity() { return entity; }
    public ItemEntity getItem() { return item; }
}
