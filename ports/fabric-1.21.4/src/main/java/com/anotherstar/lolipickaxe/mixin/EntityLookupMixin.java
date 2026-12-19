package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntityLookup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 实体管理器层：受保护实体不允许从 EntityLookup 删除。 */
@Mixin(EntityLookup.class)
public abstract class EntityLookupMixin {

    private static final java.util.concurrent.atomic.AtomicLong LOOKUP_REMOVE_CNT =
            new java.util.concurrent.atomic.AtomicLong();

    @Inject(method = "remove", at = @At("HEAD"), cancellable = true)
    private void loli$blockLookupRemove(EntityAccess entity, CallbackInfo ci) {
        long n = LOOKUP_REMOVE_CNT.incrementAndGet();
        if (n <= 5 || n % 500 == 0) {
            com.anotherstar.lolipickaxe.LoliPickaxe.LOGGER.warn("[LoliDiag] EntityLookup.remove #" + n
                    + " type=" + entity.getClass().getSimpleName());
        }
        if (entity instanceof LivingEntity living && !LoliArbiter.allowRemove(living)) {
            ci.cancel();
        }
    }
}
