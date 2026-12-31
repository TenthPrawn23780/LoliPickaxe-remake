package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.CurseRules;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 四级阶乘：死亡时不销毁带消失诅咒的物品。 */
@Mixin(PlayerEntity.class)
public abstract class PlayerCurseMixin {

    @Inject(method = "destroyVanishingCursedItems", at = @At("HEAD"), cancellable = true)
    private void loli$keepVanishingItems(CallbackInfo ci) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (CurseRules.ignoresAllCurses(self)) ci.cancel();
    }
}
