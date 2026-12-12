package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.world.server.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 实体管理器层：受保护实体不允许被世界彻底移除。
 *
 * <p>1.16.5 没有 1.17+ 的 {@code EntityLookup}/{@code EntityAccess} 抽象
 * （那套是 {@code world.level.entity} 包），实体从世界移除统一走
 * {@code ServerWorld#removeEntityComplete(Entity)}。这里在那一层再兜一次底，
 * 与 {@link EntityRemoveMixin}（拦 {@code Entity#remove()}）互补。</p>
 */
@Mixin(ServerWorld.class)
public abstract class EntityLookupMixin {

    @Inject(method = "removeEntityComplete", at = @At("HEAD"), cancellable = true, require = 0)
    private void loli$blockLookupRemove(Entity entity, CallbackInfo ci) {
        if (entity instanceof LivingEntity) {
            LivingEntity living = (LivingEntity) entity;
            if (!LoliArbiter.allowRemove(living)) ci.cancel();
        }
    }
}
