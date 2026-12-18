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
        ItemEntity self = (ItemEntity) (Object) this;
        // 只有萝莉物品才需要走拾取事件；playerTouch 每 tick 会对每个靠近玩家的掉落物调用，
        // 给普通物品发事件在手机端开销很大。
        if (!(self.getItem().getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
        EntityItemPickupEvent event = new EntityItemPickupEvent(player, self);
        EventBus.post(event);
        if (event.isCanceled()) ci.cancel();
    }
}
