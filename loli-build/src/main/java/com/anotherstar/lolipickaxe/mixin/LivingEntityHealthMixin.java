package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.LoliCombat;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import com.anotherstar.lolipickaxe.combat.Protection;
import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import com.anotherstar.lolipickaxe.combat.HealthGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.anotherstar.lolipickaxe.combat.DamageStore;
import com.anotherstar.lolipickaxe.combat.AbsoluteAttack;

/**
 * 真实伤害在场时，锁住目标的血量写入：外部模组的 setHealth 不生效，
 * 只允许本模组的真伤/死亡流程写入。没有真实伤害储存时完全不影响其他模组。
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityHealthMixin {

    @Inject(method = "setHealth", at = @At("HEAD"), cancellable = true)
    private void loli$guardTrueDamageHealth(float health, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!LoliArbiter.allowHealthWrite(self)) ci.cancel();
    }

    /** 绝对攻击账本中的目标：通用地无视外部无敌判定。 */
    @Inject(method = "isInvulnerableTo", at = @At("HEAD"), cancellable = true)
    private void loli$condemnedIgnoreInvulnerable(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (AbsoluteAttack.isCondemned(self.getUUID())) {
            cir.setReturnValue(false);
        }
    }

    /** 外部 hurt：仲裁层拒绝时直接返回 false。 */
    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void loli$guardHurt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!LoliArbiter.allowHurt(self, source)) {
            LoliCombat.keepAlive(self);
            cir.setReturnValue(false);
        }
    }

    /** 外部 die：仲裁层拒绝时取消。 */
    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void loli$guardDie(DamageSource source, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!LoliArbiter.allowDie(self)) {
            LoliCombat.keepAlive(self);
            ci.cancel();
        }
    }
}