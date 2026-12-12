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
 * 丢弃物保护：受保护实体不允许把物品丢到世界上。
 *
 * <p>1.16.5 的 {@code Entity} 只有两个丢弃入口（都带 float 偏移）：
 * {@code entityDropItem(IItemProvider, float)} 与 {@code entityDropItem(ItemStack, float)}。
 * 1.17+ 才拆成带 int 数量 / 无偏移的多个重载。</p>
 */
@Mixin(Entity.class)
public abstract class EntitySpawnDropMixin {

    @Inject(method = "entityDropItem(Lnet/minecraft/util/IItemProvider;F)Lnet/minecraft/entity/item/ItemEntity;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void loli$blockDropItemLike(IItemProvider provider, float offset,
                                        CallbackInfoReturnable<ItemEntity> cir) {
        Object self = (Object) this;
        if (self instanceof PlayerEntity) {
            PlayerEntity player = (PlayerEntity) self;
            if (!LoliArbiter.allowDrop(player)) {
                ItemStack item = new ItemStack(provider.asItem());
                // 只对萝莉物品做「丢了才补回」；其它物品直接拦下，避免外部模组
                // 「先移除再丢弃」的写法被我们补回而复制。
                if (LoliArbiter.isLoliItem(item)) LoliArbiter.restoreIfMissing(player, item);
                cir.setReturnValue(null);
            }
            return;
        }
        if (self instanceof com.anotherstar.lolipickaxe.entity.LoliEntity
                && !LoliArbiter.allowDrop((LivingEntity) self)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "entityDropItem(Lnet/minecraft/item/ItemStack;F)Lnet/minecraft/entity/item/ItemEntity;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void loli$blockDropItem(ItemStack stack, float offset,
                                    CallbackInfoReturnable<ItemEntity> cir) {
        Object self = (Object) this;
        if (self instanceof PlayerEntity) {
            PlayerEntity player = (PlayerEntity) self;
            if (!LoliArbiter.allowDrop(player)) {
                if (LoliArbiter.isLoliItem(stack)) LoliArbiter.restoreIfMissing(player, stack);
                cir.setReturnValue(null);
            }
            return;
        }
        if (self instanceof com.anotherstar.lolipickaxe.entity.LoliEntity
                && !LoliArbiter.allowDrop((LivingEntity) self)) {
            cir.setReturnValue(null);
        }
    }
}
