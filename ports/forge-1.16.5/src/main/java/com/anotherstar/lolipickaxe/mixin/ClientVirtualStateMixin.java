package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.VirtualEngine;
import net.minecraft.entity.Entity;
import net.minecraft.util.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 客户端读取层：只对“本地玩家且受保护”覆盖被外部强制写入的死亡状态。
 * 判定走 {@link VirtualEngine} 的缓存，避免在每帧热路径里扫描背包。
 *
 * <p>注意：1.16.5 的 {@code Entity#isRemoved()} 是公开字段 {@code removed}，
 * 不是方法（1.17 才改成方法），没有可注入的调用点，因此这里只覆盖
 * {@code isAlive} / {@code isInvulnerable} / {@code isInvulnerableTo}；
 * 已移除标记由 {@code ClientVirtualHealthMixin} 与每 tick 对账负责。</p>
 */
@Mixin(Entity.class)
public abstract class ClientVirtualStateMixin {

    @Inject(method = "isAlive", at = @At("HEAD"), cancellable = true)
    private void loli$clientAlive(CallbackInfoReturnable<Boolean> cir) {
        if (VirtualEngine.clientProtected(this)) cir.setReturnValue(true);
    }

    @Inject(method = "isInvulnerable", at = @At("HEAD"), cancellable = true)
    private void loli$clientInvulnerable(CallbackInfoReturnable<Boolean> cir) {
        if (VirtualEngine.clientProtected(this)) cir.setReturnValue(true);
    }

    @Inject(method = "isInvulnerableTo", at = @At("HEAD"), cancellable = true)
    private void loli$clientInvulnerableTo(DamageSource source,
                                           CallbackInfoReturnable<Boolean> cir) {
        if (VirtualEngine.clientProtected(this)) cir.setReturnValue(true);
    }
}
