package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.Protection;
import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 绝对防御：受保护玩家的任何 drop（含外部模组强制掉落）都被拒绝。 */
@Mixin(Player.class)
public abstract class PlayerDropMixin {

    // 1.20.1 的 Player 有两个 drop 重载：(ItemStack,boolean) 与 (ItemStack,boolean,boolean)。
    // 两参重载内部会委托给三参重载，因此只需拦三参入口即可同时覆盖两者；
    // 用短名 "drop" 会因重载歧义导致 mixin 注入失败，必须写全描述符。
    @Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("HEAD"), cancellable = true)
    private void loli$blockDrop(ItemStack stack, boolean throwRandomly, boolean traceItem,
                                CallbackInfoReturnable<ItemEntity> cir) {
        Player self = (Player) (Object) this;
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
