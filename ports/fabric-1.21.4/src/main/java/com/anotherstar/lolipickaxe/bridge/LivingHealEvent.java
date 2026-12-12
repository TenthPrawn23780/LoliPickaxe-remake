package com.anotherstar.lolipickaxe.bridge;

import net.minecraft.world.entity.LivingEntity;

/** 回血事件（可取消）。 */
public class LivingHealEvent extends LivingEvent {

    private final float amount;

    public LivingHealEvent(LivingEntity entity, float amount) {
        super(entity);
        this.amount = amount;
    }

    public float getAmount() { return amount; }
}
