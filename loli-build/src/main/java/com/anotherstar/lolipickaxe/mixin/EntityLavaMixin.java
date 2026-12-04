package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.ability.Factorial;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 一级阶乘集合掉落物：岩浆里不受伤、不被烧毁。 */
@Mixin(Entity.class)
public abstract class EntityLavaMixin {

    @Inject(method = "lavaHurt", at = @At("HEAD"), cancellable = true)
    private void loli$lavaHurt(CallbackInfo ci) {
        if ((Object) this instanceof ItemEntity item
                && Factorial.level(item.getItem()) >= 1) {
            item.clearFire();
            item.setRemainingFireTicks(0);
            ci.cancel();
        }
    }
}
