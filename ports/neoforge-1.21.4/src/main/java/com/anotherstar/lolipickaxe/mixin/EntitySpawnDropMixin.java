package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.Protection;
import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 绝对防御：外部模组用 Entity#spawnAtLocation 强制掉落时也拒绝。 */
/* 1.21.4：spawnAtLocation 各重载新增 ServerLevel 首参，描述符与注入方法签名同步调整。 */
@Mixin(Entity.class)
public abstract class EntitySpawnDropMixin {

    @Inject(method = "spawnAtLocation(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/ItemLike;)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At("HEAD"), cancellable = true)
    private void loli$blockSpawnDropItemLike(ServerLevel level, ItemLike stack, CallbackInfoReturnable<ItemEntity> cir) {
        Object self = (Object) this;
        if (self instanceof Player player) {
            if (!LoliArbiter.allowDrop(player)) {
                ItemStack item = new ItemStack(stack.asItem());
                // 只对萝莉物品做“丢了才补回”；其它物品直接拦下，避免外部模组
                // “先移除再 spawnAtLocation” 的写法被我们补回而复制。
                if (LoliArbiter.isLoliItem(item)) LoliArbiter.restoreIfMissing(player, item);
                cir.setReturnValue(null);
            }
            return;
        }
        if (self instanceof com.anotherstar.lolipickaxe.entity.LoliEntity loli) {
            if (!LoliArbiter.allowDrop(loli)) cir.setReturnValue(null);
        }
    }

    @Inject(method = "spawnAtLocation(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At("HEAD"), cancellable = true)
    private void loli$blockSpawnDropItem(ServerLevel level, ItemStack stack, CallbackInfoReturnable<ItemEntity> cir) {
        Object self = (Object) this;
        if (self instanceof Player player && !LoliArbiter.allowDrop(player)) {
            if (LoliArbiter.isLoliItem(stack)) LoliArbiter.restoreIfMissing(player, stack);
            cir.setReturnValue(null);
        } else if (self instanceof com.anotherstar.lolipickaxe.entity.LoliEntity loli
                && !LoliArbiter.allowDrop(loli)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "spawnAtLocation(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/ItemLike;I)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At("HEAD"), cancellable = true)
    private void loli$blockSpawnDropItemAmount(ServerLevel level, ItemLike stack, int amount, CallbackInfoReturnable<ItemEntity> cir) {
        Object self = (Object) this;
        if (self instanceof Player player && !LoliArbiter.allowDrop(player)) {
            ItemStack item = new ItemStack(stack.asItem());
            if (LoliArbiter.isLoliItem(item)) LoliArbiter.restoreIfMissing(player, item);
            cir.setReturnValue(null);
        } else if (self instanceof com.anotherstar.lolipickaxe.entity.LoliEntity loli
                && !LoliArbiter.allowDrop(loli)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "spawnAtLocation(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;F)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At("HEAD"), cancellable = true)
    private void loli$blockSpawnDropItemOffset(ServerLevel level, ItemStack stack, float offset, CallbackInfoReturnable<ItemEntity> cir) {
        Object self = (Object) this;
        if (self instanceof Player player && !LoliArbiter.allowDrop(player)) {
            if (LoliArbiter.isLoliItem(stack)) LoliArbiter.restoreIfMissing(player, stack);
            cir.setReturnValue(null);
        } else if (self instanceof com.anotherstar.lolipickaxe.entity.LoliEntity loli
                && !LoliArbiter.allowDrop(loli)) {
            cir.setReturnValue(null);
        }
    }
}
