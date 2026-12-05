package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.event.DamageOverflow;
import com.anotherstar.lolipickaxe.event.LoliCombat;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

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
        if (DamageOverflow.hasActiveTrue(self)) ci.cancel();
    }
}
