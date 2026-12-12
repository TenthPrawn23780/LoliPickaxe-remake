package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IItemProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 绝对防御：外部模组用 Entity#spawnAtLocation 强制掉落时也拒绝。
 *
 * <p>1.16.5 的四个重载描述符里，物品来源是 {@code net.minecraft.util.IItemProvider}
 * （1.20 叫 {@code ItemLike}），物品栈是 {@code net.minecraft.item.ItemStack}。</p>
 */
@Mixin(Entity.class)
public abstract class EntitySpawnDropMixin {

    @Inject(method = "spawnAtLocation(Lnet/minecraft/util/IItemProvider;)Lnet/minecraft/entity/item/ItemEntity;",
            at = @At("HEAD"), cancellable = true)
    private void loli$blockSpawnDropItemLike(IItemProvider stack, CallbackInfoReturnable<ItemEntity> cir) {
        Object self = (Object) this;
        if (self instanceof PlayerEntity) {
            PlayerEntity player = (PlayerEntity) self;
            if (!LoliArbiter.allowDrop(player)) {
                ItemStack item = new ItemStack(stack.asItem());
                // 只对萝莉物品做“丢了才补回”；其它物品直接拦下，避免外部模组
                // “先移除再 spawnAtLocation” 的写法被我们补回而复制。
                if (LoliArbiter.isLoliItem(item)) LoliArbiter.restoreIfMissing(player, item);
                cir.setReturnValue(null);
            }
            return;
        }
        if (self instanceof com.anotherstar.lolipickaxe.entity.LoliEntity) {
            if (!LoliArbiter.allowDrop((LivingEntity) self)) cir.setReturnValue(null);
        }
    }

    @Inject(method = "spawnAtLocation(Lnet/minecraft/item/ItemStack;)Lnet/minecraft/entity/item/ItemEntity;",
            at = @At("HEAD"), cancellable = true)
    private void loli$blockSpawnDropItem(ItemStack stack, CallbackInfoReturnable<ItemEntity> cir) {
        Object self = (Object) this;
        if (self instanceof PlayerEntity) {
            PlayerEntity player = (PlayerEntity) self;
            if (!LoliArbiter.allowDrop(player)) {
                if (LoliArbiter.isLoliItem(stack)) LoliArbiter.restoreIfMissing(player, stack);
                cir.setReturnValue(null);
            }
        } else if (self instanceof com.anotherstar.lolipickaxe.entity.LoliEntity
                && !LoliArbiter.allowDrop((LivingEntity) self)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "spawnAtLocation(Lnet/minecraft/util/IItemProvider;I)Lnet/minecraft/entity/item/ItemEntity;",
            at = @At("HEAD"), cancellable = true)
    private void loli$blockSpawnDropItemAmount(IItemProvider stack, int amount, CallbackInfoReturnable<ItemEntity> cir) {
        Object self = (Object) this;
        if (self instanceof PlayerEntity) {
            PlayerEntity player = (PlayerEntity) self;
            if (!LoliArbiter.allowDrop(player)) {
                ItemStack item = new ItemStack(stack.asItem());
                if (LoliArbiter.isLoliItem(item)) LoliArbiter.restoreIfMissing(player, item);
                cir.setReturnValue(null);
            }
        } else if (self instanceof com.anotherstar.lolipickaxe.entity.LoliEntity
                && !LoliArbiter.allowDrop((LivingEntity) self)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "spawnAtLocation(Lnet/minecraft/item/ItemStack;F)Lnet/minecraft/entity/item/ItemEntity;",
            at = @At("HEAD"), cancellable = true)
    private void loli$blockSpawnDropItemOffset(ItemStack stack, float offset, CallbackInfoReturnable<ItemEntity> cir) {
        Object self = (Object) this;
        if (self instanceof PlayerEntity) {
            PlayerEntity player = (PlayerEntity) self;
            if (!LoliArbiter.allowDrop(player)) {
                if (LoliArbiter.isLoliItem(stack)) LoliArbiter.restoreIfMissing(player, stack);
                cir.setReturnValue(null);
            }
        } else if (self instanceof com.anotherstar.lolipickaxe.entity.LoliEntity
                && !LoliArbiter.allowDrop((LivingEntity) self)) {
            cir.setReturnValue(null);
        }
    }
}
