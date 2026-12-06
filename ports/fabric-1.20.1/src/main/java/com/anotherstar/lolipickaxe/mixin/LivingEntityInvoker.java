package com.anotherstar.lolipickaxe.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 暴露 LivingEntity#actuallyHurt 供 Redirect 后调用。 */
@Mixin(LivingEntity.class)
public interface LivingEntityInvoker {

    @Invoker("actuallyHurt")
    void loli$actuallyHurt(DamageSource source, float amount);
}
