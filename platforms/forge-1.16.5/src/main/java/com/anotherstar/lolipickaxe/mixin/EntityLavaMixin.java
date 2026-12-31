package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.core.Factorial;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 一级阶乘集合掉落物：岩浆里不受伤、不被烧毁。 */
@Mixin(Entity.class)
public abstract class EntityLavaMixin {

    @Inject(method = "setOnFireFromLava", at = @At("HEAD"), cancellable = true)
    private void loli$lavaHurt(CallbackInfo ci) {
        if ((Object) this instanceof ItemEntity) {
            ItemEntity item = (ItemEntity) (Object) this;
            if (Factorial.level(item.getItem()) < 1) return;
            item.extinguish();
            item.setFire(0);
            ci.cancel();
        }
    }
}
