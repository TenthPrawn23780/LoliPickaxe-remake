package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.core.Factorial;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 掉落物保护：一级防火，二级起免疫任何伤害（/kill 由 DropGuardEvents 补回）。 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityHurtMixin {

    /** 1.21.4：ItemEntity#hurt → hurtServer(ServerLevel, ...)。 */
    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void loli$hurt(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        ItemEntity self = (ItemEntity) (Object) this;
        int factorialLevel = Factorial.level(self.getItem());
        if (factorialLevel >= 2) {
            cir.setReturnValue(false);
            return;
        }
        if (factorialLevel >= 1 && source.is(DamageTypeTags.IS_FIRE)) {
            self.clearFire();
            self.setRemainingFireTicks(0);
            cir.setReturnValue(false);
        }
    }
}
