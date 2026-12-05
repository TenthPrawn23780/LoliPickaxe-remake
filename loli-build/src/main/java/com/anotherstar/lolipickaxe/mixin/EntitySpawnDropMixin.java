package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.Protection;
import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 绝对防御：外部模组用 Entity#spawnAtLocation 强制掉落时也拒绝。 */
@Mixin(Entity.class)
public abstract class EntitySpawnDropMixin {

    @Inject(method = "spawnAtLocation", at = @At("HEAD"), cancellable = true)
    private void loli$blockSpawnDrop(ItemStack stack, CallbackInfoReturnable<ItemEntity> cir) {
        Object self = (Object) this;
        if (self instanceof Player player) {
            if (!LoliArbiter.allowDrop(player)) cir.setReturnValue(null);
            return;
        }
        if (self instanceof com.anotherstar.lolipickaxe.entity.LoliEntity loli) {
            if (!LoliArbiter.allowDrop(loli)) cir.setReturnValue(null);
        }
    }
}
