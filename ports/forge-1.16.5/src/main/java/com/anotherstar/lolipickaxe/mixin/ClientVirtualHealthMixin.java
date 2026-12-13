package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.VirtualEngine;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 客户端读取层：受保护的本地玩家显示为满血且未死亡。 */
@Mixin(LivingEntity.class)
public abstract class ClientVirtualHealthMixin {

    /**
     * 受保护的本地玩家必须报告「存活」。
     *
     * <p>这里原来返回 {@code false}，等于告诉客户端「这个玩家已经死了」。
     * 后果是 {@code ContainerScreen.tick()} 每 tick 都会执行
     * {@code player.closeContainer()}，任何容器界面（储物室/黑名单）刚打开就被关掉；
     * 同时死亡界面也会不断被触发。{@code LivingEntity#isAlive()} 的原版实现是
     * {@code !removed && getHealth() > 0}，血量被外部写成 0 时就会为 false。</p>
     */
    @Inject(method = "isAlive", at = @At("HEAD"), cancellable = true)
    private void loli$clientDead(CallbackInfoReturnable<Boolean> cir) {
        if (VirtualEngine.clientProtected(this)) cir.setReturnValue(true);
    }

    @Inject(method = "getHealth", at = @At("HEAD"), cancellable = true)
    private void loli$clientHealth(CallbackInfoReturnable<Float> cir) {
        if (VirtualEngine.clientProtected(this)) {
            // 最大生命可能被外部改成 0，这里给一个下限，避免血条显示为空。
            LivingEntity self = (LivingEntity) (Object) this;
            cir.setReturnValue(Math.max(20.0F, self.getMaxHealth()));
        }
    }
}
