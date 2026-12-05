package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.AbsoluteAttack;
import com.anotherstar.lolipickaxe.combat.HealthGuard;
import com.anotherstar.lolipickaxe.combat.Protection;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 取巧层：受保护目标的生命值/死亡状态读取永远返回满血、未死亡。 */
@Mixin(LivingEntity.class)
public abstract class VirtualHealthMixin {

    @Inject(method = "getHealth", at = @At("HEAD"), cancellable = true)
    private void loli$virtualHealth(CallbackInfoReturnable<Float> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level() == null) return;
        // 绝对攻击目标：即使对方内存里写的是满血，读取也强制为 0。
        if (AbsoluteAttack.isCondemned(self.getUUID())) {
            cir.setReturnValue(0.0F);
            return;
        }
        if (HealthGuard.isForceKilling(self)) return;
        if (Protection.isProtected(self)) cir.setReturnValue(self.getMaxHealth());
    }

    @Inject(method = "isDeadOrDying", at = @At("HEAD"), cancellable = true)
    private void loli$virtualDead(CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (AbsoluteAttack.isCondemned(self.getUUID())) {
            cir.setReturnValue(true);
            return;
        }
        if (HealthGuard.isForceKilling(self)) return;
        if (Protection.isProtected(self)) cir.setReturnValue(false);
    }
}
