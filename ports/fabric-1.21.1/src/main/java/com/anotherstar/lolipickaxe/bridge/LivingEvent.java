package com.anotherstar.lolipickaxe.bridge;

import net.minecraft.world.entity.LivingEntity;

/** 生物事件基类。 */
public class LivingEvent extends Event {

    private final LivingEntity entity;

    public LivingEvent(LivingEntity entity) { this.entity = entity; }

    public LivingEntity getEntity() { return entity; }

    /** 每 tick 触发的生物事件。 */
    public static class LivingTickEvent extends LivingEvent {
        public LivingTickEvent(LivingEntity entity) { super(entity); }
    }
}
