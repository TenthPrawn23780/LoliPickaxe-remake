package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.ability.Factorial;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 掉落物保护：一级防火，二级起免疫任何伤害（/kill 由 LoliGuardEvents 补回）。 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityHurtMixin {

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void loli$hurt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        ItemEntity self = (ItemEntity) (Object) this;
        int level = Factorial.level(self.getItem());
        if (level >= 2) {
            cir.setReturnValue(false);
            return;
        }
        if (level >= 1 && source.is(DamageTypeTags.IS_FIRE)) {
            self.clearFire();
            self.setRemainingFireTicks(0);
            cir.setReturnValue(false);
        }
    }
}
