package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.LoliCombat;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import com.anotherstar.lolipickaxe.combat.Protection;
import com.anotherstar.lolipickaxe.combat.HealthGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.anotherstar.lolipickaxe.combat.DamageStore;

/**
 * 真实伤害在场时，锁住目标的血量写入：外部模组的 setHealth 不生效，
 * 只允许本模组的真伤/死亡流程写入。没有真实伤害储存时完全不影响其他模组。
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityHealthMixin {

    @Inject(method = "setHealth", at = @At("HEAD"), cancellable = true)
    private void loli$guardTrueDamageHealth(float health, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (LoliCombat.isHealthWriteAllowed()) return;
        // 绝对防御：任何外部模组直接写血量都无效（含绕过伤害事件的强制 setHealth）。
        if (Protection.isProtected(self)) {
            ci.cancel();
            return;
        }
        if (DamageStore.hasActiveTrue(self)) ci.cancel();
    }

    /** 绝对防御：外部 hurt 直接返回 false，覆盖不走 Forge 伤害事件的武器。 */
    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void loli$guardHurt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (HealthGuard.isForceKilling(self) || LoliCombat.isHealthWriteAllowed()) return;
        if (Protection.isProtected(self)) {
            LoliCombat.keepAlive(self);
            cir.setReturnValue(false);
        }
    }

    /** 绝对防御：外部直接 die 也取消，避免绕过 LivingDeathEvent。 */
    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void loli$guardDie(DamageSource source, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (HealthGuard.isForceKilling(self) || LoliCombat.isHealthWriteAllowed()) return;
        if (Protection.isProtected(self)) {
            // 实体萝莉允许走自己的 die，以便立刻补生成；玩家死亡仍拦截。
            if (self instanceof com.anotherstar.lolipickaxe.entity.LoliEntity) return;
            LoliCombat.keepAlive(self);
            ci.cancel();
        }
    }
}
