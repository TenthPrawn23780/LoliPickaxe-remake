package com.anotherstar.lolipickaxe.bridge;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** 死亡事件（可取消，取消后保持存活）。 */
public class LivingDeathEvent extends LivingEvent {

    private final DamageSource source;

    public LivingDeathEvent(LivingEntity entity, DamageSource source) {
        super(entity);
        this.source = source;
    }

    public DamageSource getSource() { return source; }
}
