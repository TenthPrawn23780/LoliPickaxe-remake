package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.bridge.EventBus;
import com.anotherstar.lolipickaxe.bridge.ItemTossEvent;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 玩家丢出物品：等价 Forge ItemTossEvent。 */
@Mixin(Player.class)
public abstract class PlayerMixin {

    @Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("RETURN"), cancellable = true)
    private void loli$itemToss(ItemStack stack, boolean dropAround, boolean traceItem,
                               CallbackInfoReturnable<ItemEntity> cir) {
        Player self = (Player) (Object) this;
        ItemEntity entity = cir.getReturnValue();
        if (entity == null || self.level().isClientSide()) return;
        ItemTossEvent event = new ItemTossEvent(self, entity);
        EventBus.post(event);
        if (event.isCanceled()) {
            entity.discard();
            cir.setReturnValue(null);
        }
    }
}
