package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.VirtualEngine;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 客户端读取层：受保护的本地玩家显示为满血且未死亡。 */
@Mixin(LivingEntity.class)
public abstract class ClientVirtualHealthMixin {

    @Inject(method = "isDeadOrDying", at = @At("HEAD"), cancellable = true)
    private void loli$clientDead(CallbackInfoReturnable<Boolean> cir) {
        if (VirtualEngine.clientProtected(this)) cir.setReturnValue(false);
    }

    @Inject(method = "getHealth", at = @At("HEAD"), cancellable = true)
    private void loli$clientHealth(CallbackInfoReturnable<Float> cir) {
        if (VirtualEngine.clientProtected(this)) {
            cir.setReturnValue(((LivingEntity) (Object) this).getMaxHealth());
        }
    }
}
