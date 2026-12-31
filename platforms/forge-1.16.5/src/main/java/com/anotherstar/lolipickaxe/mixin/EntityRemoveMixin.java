package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import com.anotherstar.lolipickaxe.combat.VirtualEngine;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 虚拟引擎的实体层：
 * - 受保护实体不能被 remove；
 * - 受保护实体对所有伤害来源免疫；
 * - 击杀账本中的目标反过来无视一切无敌标记。
 *
 * <p>1.16.5 没有 {@code Entity.RemovalReason}（1.17+ 才有），
 * 实体移除只有无参 {@code remove()}，所以这里直接拦无参版本；
 * 无参 remove() 会被原版的 kill / 丢弃 / 区块卸载之外的显式移除走到。</p>
 *
 * <p>全部只读 {@link VirtualEngine} 与击杀账本的 O(1) 判定。</p>
 */
@Mixin(Entity.class)
public abstract class EntityRemoveMixin {

    @Inject(method = "remove()V", at = @At("HEAD"), cancellable = true)
    private void loli$blockRemove(CallbackInfo ci) {
        Object raw = (Object) this;
        if (!(raw instanceof LivingEntity)) return;
        LivingEntity self = (LivingEntity) raw;
        if (!LoliArbiter.allowRemove(self)) ci.cancel();
    }

    /** 击杀账本目标：无视外部无敌；受保护实体：对所有来源免疫。 */
    @Inject(method = "isInvulnerableTo", at = @At("HEAD"), cancellable = true)
    private void loli$invulnerableTo(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        Object raw = (Object) this;
        if (!(raw instanceof LivingEntity)) return;
        LivingEntity self = (LivingEntity) raw;
        if (VirtualEngine.condemned(self)) {
            cir.setReturnValue(false);
            return;
        }
        if (VirtualEngine.readProtected(self)) cir.setReturnValue(true);
    }

    @Inject(method = "isInvulnerable", at = @At("HEAD"), cancellable = true)
    private void loli$invulnerable(CallbackInfoReturnable<Boolean> cir) {
        Object raw = (Object) this;
        if (!(raw instanceof LivingEntity)) return;
        LivingEntity self = (LivingEntity) raw;
        if (VirtualEngine.condemned(self)) {
            cir.setReturnValue(false);
            return;
        }
        if (VirtualEngine.readProtected(self)) cir.setReturnValue(true);
    }
}
