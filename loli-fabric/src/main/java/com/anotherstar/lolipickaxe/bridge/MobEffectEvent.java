package com.anotherstar.lolipickaxe.bridge;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/** 状态效果事件，嵌套类与 Forge 对齐。 */
public class MobEffectEvent extends LivingEvent {

    private final MobEffectInstance effectInstance;

    public MobEffectEvent(LivingEntity entity, MobEffectInstance effectInstance) {
        super(entity);
        this.effectInstance = effectInstance;
    }

    public MobEffectInstance getEffectInstance() { return effectInstance; }

    /** 即将添加状态效果时触发；setResult(DENY) 表示拒绝。 */
    public static class Applicable extends MobEffectEvent {
        public Applicable(LivingEntity entity, MobEffectInstance effectInstance) { super(entity, effectInstance); }
    }
}
