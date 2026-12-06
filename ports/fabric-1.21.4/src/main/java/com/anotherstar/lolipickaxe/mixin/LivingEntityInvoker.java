package com.anotherstar.lolipickaxe.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 暴露 LivingEntity#actuallyHurt 供 Redirect 后调用。 */
@Mixin(LivingEntity.class)
public interface LivingEntityInvoker {

    /** 1.21.4：actuallyHurt 增加 ServerLevel 首参。 */
    @Invoker("actuallyHurt")
    void loli$actuallyHurt(ServerLevel level, DamageSource source, float amount);
}
