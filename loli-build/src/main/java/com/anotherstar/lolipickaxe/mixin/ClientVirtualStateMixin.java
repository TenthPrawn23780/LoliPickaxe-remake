package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.ClientGuard;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 客户端读取层：只对“本地玩家且受保护”覆盖被外部强制写入的死亡/移除状态。
 * 判定走 {@link ClientGuard} 的缓存，避免在每帧热路径里扫描背包。
 */
@Mixin(Entity.class)
public abstract class ClientVirtualStateMixin {

    @Inject(method = "isRemoved", at = @At("HEAD"), cancellable = true)
    private void loli$clientRemoved(CallbackInfoReturnable<Boolean> cir) {
        if (ClientGuard.isProtectedLocal(this)) cir.setReturnValue(false);
    }

    @Inject(method = "isAlive", at = @At("HEAD"), cancellable = true)
    private void loli$clientAlive(CallbackInfoReturnable<Boolean> cir) {
        if (ClientGuard.isProtectedLocal(this)) cir.setReturnValue(true);
    }
}
