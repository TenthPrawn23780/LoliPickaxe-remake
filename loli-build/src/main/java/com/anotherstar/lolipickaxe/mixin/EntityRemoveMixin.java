package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.HealthGuard;
import com.anotherstar.lolipickaxe.combat.Protection;
import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import com.anotherstar.lolipickaxe.combat.AbsoluteAttack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 绝对防御：保护实体不会被外部模组 remove/discard/kill。 */
@Mixin(Entity.class)
public abstract class EntityRemoveMixin {

    @Inject(method = "remove", at = @At("HEAD"), cancellable = true)
    private void loli$blockRemove(Entity.RemovalReason reason, CallbackInfo ci) {
        if (reason != Entity.RemovalReason.KILLED && reason != Entity.RemovalReason.DISCARDED) return;
        Object raw = (Object) this;
        if (!(raw instanceof LivingEntity self)) return;
        if (!LoliArbiter.allowRemove(self)) ci.cancel();
    }

    /** 绝对攻击账本目标：通用地无视外部无敌判定（isInvulnerableTo 声明在 Entity）。 */
    @Inject(method = "isInvulnerableTo", at = @At("HEAD"), cancellable = true)
    private void loli$condemnedIgnoreInvulnerable(net.minecraft.world.damagesource.DamageSource source,
                                                  CallbackInfoReturnable<Boolean> cir) {
        Object raw = (Object) this;
        if (raw instanceof LivingEntity living && AbsoluteAttack.isCondemned(living.getUUID())) {
            cir.setReturnValue(false);
        }
    }

    /** 绝对攻击账本目标：通用地关闭外部无敌标记。 */
    @Inject(method = "isInvulnerable", at = @At("HEAD"), cancellable = true)
    private void loli$condemnedInvulnerable(CallbackInfoReturnable<Boolean> cir) {
        Object raw = (Object) this;
        if (raw instanceof LivingEntity living && AbsoluteAttack.isCondemned(living.getUUID())) {
            cir.setReturnValue(false);
        }
    }

    /** 外部直接 setRemoved 也拦截。 */
    @Inject(method = "setRemoved", at = @At("HEAD"), cancellable = true)
    private void loli$blockSetRemoved(Entity.RemovalReason reason, CallbackInfo ci) {
        if (reason != Entity.RemovalReason.KILLED && reason != Entity.RemovalReason.DISCARDED) return;
        Object raw = (Object) this;
        if (!(raw instanceof LivingEntity self)) return;
        if (!LoliArbiter.allowRemove(self)) ci.cancel();
    }
}
