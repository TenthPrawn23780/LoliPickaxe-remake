package com.anotherstar.lolipickaxe.bridge;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;

import java.util.List;

/** 死亡掉落事件：可直接增删掉落物列表。 */
public class LivingDropsEvent extends LivingEvent {

    private final List<ItemEntity> drops;

    public LivingDropsEvent(LivingEntity entity, List<ItemEntity> drops) {
        super(entity);
        this.drops = drops;
    }

    public List<ItemEntity> getDrops() { return drops; }
}
