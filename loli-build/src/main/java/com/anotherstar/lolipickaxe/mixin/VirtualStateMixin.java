package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.AbsoluteAttack;
import com.anotherstar.lolipickaxe.combat.HealthGuard;
import com.anotherstar.lolipickaxe.combat.Protection;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 取巧层：不跟 Native Agent 抢内存，而是让“读”永远得到防御状态。
 * 外部把 health 写成 0、把 removed 写成 true，原版逻辑读到的仍是满血/存活/未移除。
 * 只对受保护目标生效；没有萝莉时完全放行。
 */
@Mixin(Entity.class)
public abstract class VirtualStateMixin {

    @Inject(method = "isRemoved", at = @At("HEAD"), cancellable = true)
    private void loli$virtualRemoved(CallbackInfoReturnable<Boolean> cir) {
        Object self = (Object) this;
        if (!(self instanceof Player) && !(self instanceof LoliEntity)) return;
        if (!(self instanceof LivingEntity living)) return;
        if (AbsoluteAttack.isCondemned(living.getUUID())) {
            cir.setReturnValue(false);
            return;
        }
        if (HealthGuard.isForceKilling(living)) return;
        if (Protection.isProtected(living)) cir.setReturnValue(false);
    }

    @Inject(method = "isAlive", at = @At("HEAD"), cancellable = true)
    private void loli$virtualAlive(CallbackInfoReturnable<Boolean> cir) {
        Object self = (Object) this;
        if (!(self instanceof LivingEntity living)) return;
        if (AbsoluteAttack.isCondemned(living.getUUID())) {
            cir.setReturnValue(false);
            return;
        }
        if (HealthGuard.isForceKilling(living)) return;
        if (Protection.isProtected(living)) cir.setReturnValue(true);
    }
}
