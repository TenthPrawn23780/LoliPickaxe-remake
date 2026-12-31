package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.util.DropCapture;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** 捕获死亡掉落物，供 LivingEntityMixin 触发掉落事件。 */
@Mixin(Entity.class)
public abstract class EntityMixin {

    @Inject(method = "spawnAtLocation(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;F)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("RETURN"))
    private void loli$captureDrop(ServerLevel level, ItemStack stack, float offsetY, CallbackInfoReturnable<ItemEntity> cir) {
        List<ItemEntity> drops = DropCapture.DROPS.get();
        ItemEntity entity = cir.getReturnValue();
        if (drops != null && entity != null) drops.add(entity);
    }
}
