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
 * <p>注意：{@code isAlive} 不在这里注入 —— {@code LivingEntity} 重写了它，
 * 注入 {@code Entity} 永远不会生效；存活判定由 {@code ClientVirtualHealthMixin}
 * 在 {@code LivingEntity} 上处理。</p>
 */
@Mixin(Entity.class)
public abstract class ClientVirtualStateMixin {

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
