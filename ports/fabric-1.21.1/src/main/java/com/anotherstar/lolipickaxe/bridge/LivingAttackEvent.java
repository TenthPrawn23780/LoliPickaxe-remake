package com.anotherstar.lolipickaxe.bridge;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** 受击判定（无敌帧判定之前，可取消）。 */
public class LivingAttackEvent extends LivingEvent {

    private final DamageSource source;
    private float amount;

    public LivingAttackEvent(LivingEntity entity, DamageSource source, float amount) {
        super(entity);
        this.source = source;
        this.amount = amount;
    }

    public DamageSource getSource() { return source; }
    public float getAmount() { return amount; }
    public void setAmount(float amount) { this.amount = amount; }
}
