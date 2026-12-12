package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.AbsoluteAttack;
import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import com.anotherstar.lolipickaxe.combat.VirtualEngine;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 虚拟引擎的实体层：
 * - 受保护实体不能被 remove / setRemoved；
 * - 受保护实体对所有伤害来源免疫；
 * - 击杀账本中的目标反过来无视一切无敌标记。
 *
 * <p>全部只读 {@link VirtualEngine} 与击杀账本的 O(1) 判定。</p>
 */
@Mixin(Entity.class)
public abstract class EntityRemoveMixin {

    @Inject(method = "remove", at = @At("HEAD"), cancellable = true)
    private void loli$blockRemove(Entity.RemovalReason reason, CallbackInfo ci) {
        if (reason != Entity.RemovalReason.KILLED && reason != Entity.RemovalReason.DISCARDED) return;
        Object raw = (Object) this;
        if (!(raw instanceof LivingEntity self)) return;
        if (!LoliArbiter.allowRemove(self)) ci.cancel();
    }

    @Inject(method = "setRemoved", at = @At("HEAD"), cancellable = true)
    private void loli$blockSetRemoved(Entity.RemovalReason reason, CallbackInfo ci) {
        if (reason != Entity.RemovalReason.KILLED && reason != Entity.RemovalReason.DISCARDED) return;
        Object raw = (Object) this;
        if (!(raw instanceof LivingEntity self)) return;
        if (!LoliArbiter.allowRemove(self)) ci.cancel();
    }

    /** 击杀账本目标：无视外部无敌；受保护实体：对所有来源免疫。
     *  1.21.4：Entity#isInvulnerableTo 改名为 isInvulnerableToBase。 */
    @Inject(method = "isInvulnerableToBase", at = @At("HEAD"), cancellable = true)
    private void loli$invulnerableTo(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        Object raw = (Object) this;
        if (!(raw instanceof LivingEntity self)) return;
        if (VirtualEngine.condemned(self)) {
            cir.setReturnValue(false);
            return;
        }
        if (VirtualEngine.readProtected(self)) cir.setReturnValue(true);
    }

    @Inject(method = "isInvulnerable", at = @At("HEAD"), cancellable = true)
    private void loli$invulnerable(CallbackInfoReturnable<Boolean> cir) {
        Object raw = (Object) this;
        if (!(raw instanceof LivingEntity self)) return;
        if (VirtualEngine.condemned(self)) {
            cir.setReturnValue(false);
            return;
        }
        if (VirtualEngine.readProtected(self)) cir.setReturnValue(true);
    }
}
