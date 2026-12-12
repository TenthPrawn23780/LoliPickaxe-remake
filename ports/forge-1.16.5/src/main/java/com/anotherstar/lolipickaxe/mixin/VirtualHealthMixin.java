package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.AbsoluteAttack;
import com.anotherstar.lolipickaxe.combat.HealthGuard;
import com.anotherstar.lolipickaxe.combat.VirtualEngine;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 服务端读取层：受保护目标始终满血/未死亡。
 *
 * <p>getHealth/isDeadOrDying 是极热路径，这里只做 O(1) 判定：
 * 击杀账本查表、强制击杀查表、受保护查线程安全快照，绝不在里面对背包做扫描。</p>
 */
@Mixin(LivingEntity.class)
public abstract class VirtualHealthMixin {

    @Inject(method = "getHealth", at = @At("HEAD"), cancellable = true)
    private void loli$virtualHealth(CallbackInfoReturnable<Float> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.world == null || self.world.isRemote) return;
        if (HealthGuard.isRawRead()) return;
        if (!(self instanceof PlayerEntity)) return;
        PlayerEntity player = (PlayerEntity) self;
        if (HealthGuard.isForceKilling(self)) return;
        if (AbsoluteAttack.isCondemned(self.getUniqueID())) {
            cir.setReturnValue(0.0F);
            return;
        }
        if (VirtualEngine.serverProtected(player.getUniqueID())) {
            cir.setReturnValue(Math.max(1.0F, self.getMaxHealth()));
        }
    }

    @Inject(method = "isDeadOrDying", at = @At("HEAD"), cancellable = true)
    private void loli$virtualDead(CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.world == null || self.world.isRemote) return;
        if (HealthGuard.isRawRead()) return;
        if (!(self instanceof PlayerEntity)) return;
        PlayerEntity player = (PlayerEntity) self;
        if (AbsoluteAttack.isCondemned(self.getUniqueID())) {
            cir.setReturnValue(true);
            return;
        }
        if (HealthGuard.isForceKilling(self)) return;
        if (VirtualEngine.serverProtected(player.getUniqueID())) cir.setReturnValue(false);
    }
}
