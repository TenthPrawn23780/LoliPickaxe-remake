package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.AbsoluteAttack;
import com.anotherstar.lolipickaxe.combat.HealthGuard;
import com.anotherstar.lolipickaxe.combat.Protection;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 服务端读取层：受保护目标始终满血/未死亡；客户端保持真实状态，避免假死渲染。 */
@Mixin(LivingEntity.class)
public abstract class VirtualHealthMixin {

    @Inject(method = "getHealth", at = @At("HEAD"), cancellable = true)
    private void loli$virtualHealth(CallbackInfoReturnable<Float> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level() == null || self.level().isClientSide()) return;
        if (HealthGuard.isForceKilling(self)) return;
        if (AbsoluteAttack.isCondemned(self.getUUID())) {
            cir.setReturnValue(0.0F);
            return;
        }
        if (Protection.isProtected(self)) cir.setReturnValue(self.getMaxHealth());
    }

    @Inject(method = "isDeadOrDying", at = @At("HEAD"), cancellable = true)
    private void loli$virtualDead(CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level() == null || self.level().isClientSide()) return;
        if (AbsoluteAttack.isCondemned(self.getUUID())) {
            cir.setReturnValue(true);
            return;
        }
        if (HealthGuard.isForceKilling(self)) return;
        if (Protection.isProtected(self)) cir.setReturnValue(false);
    }
}
