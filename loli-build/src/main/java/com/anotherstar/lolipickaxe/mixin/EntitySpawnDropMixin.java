package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.Protection;
import com.anotherstar.lolipickaxe.combat.LoliArbiter;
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
@Mixin(Entity.class)
public abstract class EntitySpawnDropMixin {

    @Inject(method = "spawnAtLocation(Lnet/minecraft/world/level/ItemLike;)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At("HEAD"), cancellable = true)
    private void loli$blockSpawnDropItemLike(ItemLike stack, CallbackInfoReturnable<ItemEntity> cir) {
        Object self = (Object) this;
        if (self instanceof Player player) {
            if (!LoliArbiter.allowDrop(player)) {
                LoliArbiter.restoreIfMissing(player, new ItemStack(stack.asItem()));
                cir.setReturnValue(null);
            }
            return;
        }
        if (self instanceof com.anotherstar.lolipickaxe.entity.LoliEntity loli) {
            if (!LoliArbiter.allowDrop(loli)) cir.setReturnValue(null);
        }
    }

    @Inject(method = "spawnAtLocation(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At("HEAD"), cancellable = true)
    private void loli$blockSpawnDropItem(ItemStack stack, CallbackInfoReturnable<ItemEntity> cir) {
        Object self = (Object) this;
        if (self instanceof Player player && !LoliArbiter.allowDrop(player)) {
            LoliArbiter.restoreIfMissing(player, stack);
            cir.setReturnValue(null);
        } else if (self instanceof com.anotherstar.lolipickaxe.entity.LoliEntity loli
                && !LoliArbiter.allowDrop(loli)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "spawnAtLocation(Lnet/minecraft/world/level/ItemLike;I)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At("HEAD"), cancellable = true)
    private void loli$blockSpawnDropItemAmount(ItemLike stack, int amount, CallbackInfoReturnable<ItemEntity> cir) {
        Object self = (Object) this;
        if (self instanceof Player player && !LoliArbiter.allowDrop(player)) {
            LoliArbiter.restoreIfMissing(player, new ItemStack(stack.asItem()));
            cir.setReturnValue(null);
        } else if (self instanceof com.anotherstar.lolipickaxe.entity.LoliEntity loli
                && !LoliArbiter.allowDrop(loli)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "spawnAtLocation(Lnet/minecraft/world/item/ItemStack;F)Lnet/minecraft/world/entity/item/ItemEntity;", at = @At("HEAD"), cancellable = true)
    private void loli$blockSpawnDropItemOffset(ItemStack stack, float offset, CallbackInfoReturnable<ItemEntity> cir) {
        Object self = (Object) this;
        if (self instanceof Player player && !LoliArbiter.allowDrop(player)) {
            LoliArbiter.restoreIfMissing(player, stack);
            cir.setReturnValue(null);
        } else if (self instanceof com.anotherstar.lolipickaxe.entity.LoliEntity loli
                && !LoliArbiter.allowDrop(loli)) {
            cir.setReturnValue(null);
        }
    }
}
