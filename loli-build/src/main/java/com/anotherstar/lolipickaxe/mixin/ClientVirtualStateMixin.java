package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 只作用于客户端本地萝莉持有者：覆盖 ArcaneVortex 的 FORCE_DEATH 读取，
 * 避免客户端被强制判死、死亡界面、不能移动。
 */
@Mixin(Entity.class)
public abstract class ClientVirtualStateMixin {

    @Inject(method = "isRemoved", at = @At("HEAD"), cancellable = true)
    private void loli$clientRemoved(CallbackInfoReturnable<Boolean> cir) {
        if (clientLoliPlayer(this)) cir.setReturnValue(false);
    }

    @Inject(method = "isAlive", at = @At("HEAD"), cancellable = true)
    private void loli$clientAlive(CallbackInfoReturnable<Boolean> cir) {
        if (clientLoliPlayer(this)) cir.setReturnValue(true);
    }

    private static boolean clientLoliPlayer(Object entity) {
        if (!(entity instanceof Player player) || player.level() == null || !player.level().isClientSide()) return false;
        return !HeldLoliEvents.findUsablePickaxes(player).isEmpty();
    }
}
