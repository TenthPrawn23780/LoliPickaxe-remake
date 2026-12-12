package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.Protection;
import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 绝对防御：受保护玩家的任何 drop（含外部模组强制掉落）都被拒绝。 */
@Mixin(PlayerEntity.class)
public abstract class PlayerDropMixin {

    @Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
    private void loli$blockDrop(ItemStack stack, boolean throwRandomly, CallbackInfoReturnable<ItemEntity> cir) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (!LoliArbiter.allowDrop(self)) {
            // 拦下掉落时物品往往已经被调用方从背包里扣掉了（ServerPlayer#drop 先扣再 spawn），
            // 只返回 null 会让物品凭空消失。这里按「背包里没有就补回」兜底，
            // 背包满了则进专属储物室，保证任何物品都不会因为被拦截而丢失。
            LoliArbiter.restoreIfMissing(self, stack);
            cir.setReturnValue(null);
        }
    }
}
