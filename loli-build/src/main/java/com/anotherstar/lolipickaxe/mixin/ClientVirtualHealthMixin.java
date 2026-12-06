package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 客户端本地萝莉持有者：强制满血、未死亡。 */
@Mixin(LivingEntity.class)
public abstract class ClientVirtualHealthMixin {

    @Inject(method = "isDeadOrDying", at = @At("HEAD"), cancellable = true)
    private void loli$clientDead(CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof Player player) || player.level() == null || !player.level().isClientSide()) return;
        if (!HeldLoliEvents.findUsablePickaxes(player).isEmpty()) cir.setReturnValue(false);
    }

    @Inject(method = "getHealth", at = @At("HEAD"), cancellable = true)
    private void loli$clientHealth(CallbackInfoReturnable<Float> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof Player player) || player.level() == null || !player.level().isClientSide()) return;
        if (!HeldLoliEvents.findUsablePickaxes(player).isEmpty()) {
            cir.setReturnValue(Math.max(20.0F, self.getMaxHealth()));
        }
    }
}
