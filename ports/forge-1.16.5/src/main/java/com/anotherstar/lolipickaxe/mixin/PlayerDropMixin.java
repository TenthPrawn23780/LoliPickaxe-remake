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
        if (LoliArbiter.allowDrop(self)) return;
        // 只拦「萝莉镐」这一件关键物品；其它物品（升级材料等）允许正常掉落。
        // 关键点：调用方通常已经先把物品从背包扣掉了（ServerPlayer#drop 先 decrStackSize
        // 再 dropItem），只返回 null 会让物品凭空消失。这里直接把物品放回背包，
        // 放不下就进专属储物室，保证任何情况下都不会丢。
        if (!LoliArbiter.isLoliItem(stack)) return;
        ItemStack back = stack.copy();
        if (!self.inventory.addItemStackToInventory(back)) {
            com.anotherstar.lolipickaxe.storage.UltimateStorage.store(self.getUniqueID(), back);
        }
        cir.setReturnValue(null);
    }
}
