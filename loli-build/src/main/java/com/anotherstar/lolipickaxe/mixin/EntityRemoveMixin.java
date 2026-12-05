package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.HealthGuard;
import com.anotherstar.lolipickaxe.combat.Protection;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 绝对防御：保护实体不会被外部模组 remove/discard/kill。 */
@Mixin(Entity.class)
public abstract class EntityRemoveMixin {

    @Inject(method = "remove", at = @At("HEAD"), cancellable = true)
    private void loli$blockRemove(Entity.RemovalReason reason, CallbackInfo ci) {
        if (reason != Entity.RemovalReason.KILLED && reason != Entity.RemovalReason.DISCARDED) return;
        if (!(this instanceof LivingEntity self)) return;
        // 实体萝莉靠自身 remove/die 立即补生成，不能阻止移除，否则会原体+复制体共存。
        if (self instanceof com.anotherstar.lolipickaxe.entity.LoliEntity) return;
        if (HealthGuard.isForceKilling(self)) return;
        if (Protection.isProtected(self)) ci.cancel();
    }

    /** 外部直接 setRemoved（ArcaneVortex Native Agent 常见路径）也拦截。 */
    @Inject(method = "setRemoved", at = @At("HEAD"), cancellable = true)
    private void loli$blockSetRemoved(Entity.RemovalReason reason, CallbackInfo ci) {
        if (reason != Entity.RemovalReason.KILLED && reason != Entity.RemovalReason.DISCARDED) return;
        if (!(this instanceof LivingEntity self)) return;
        // 实体萝莉靠自身 remove/die 立即补生成，不能阻止移除，否则会原体+复制体共存。
        if (self instanceof com.anotherstar.lolipickaxe.entity.LoliEntity) return;
        if (HealthGuard.isForceKilling(self)) return;
        if (Protection.isProtected(self)) ci.cancel();
    }
}
