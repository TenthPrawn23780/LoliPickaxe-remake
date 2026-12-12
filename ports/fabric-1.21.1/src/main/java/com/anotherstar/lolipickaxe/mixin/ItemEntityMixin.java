package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.bridge.EntityItemPickupEvent;
import com.anotherstar.lolipickaxe.bridge.EventBus;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 拾取限制：制作者以外的玩家不能捡起。 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin {

    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void loli$pickup(Player player, CallbackInfo ci) {
        EntityItemPickupEvent event = new EntityItemPickupEvent(player, (ItemEntity) (Object) this);
        EventBus.post(event);
        if (event.isCanceled()) ci.cancel();
    }
}
