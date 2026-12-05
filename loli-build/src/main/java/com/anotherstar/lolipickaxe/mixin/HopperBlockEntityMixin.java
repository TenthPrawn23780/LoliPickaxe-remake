package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.ability.Factorial;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 四级起：萝莉不能被漏斗吸入/转移。 */
@Mixin(HopperBlockEntity.class)
public abstract class HopperBlockEntityMixin {

    @Inject(method = "tryMoveInItem", at = @At("HEAD"), cancellable = true)
    private static void loli$blockHopper(Container source, Container destination, ItemStack stack,
                                         int slot, Direction direction,
                                         CallbackInfoReturnable<ItemStack> cir) {
        if (stack != null && !stack.isEmpty()
                && stack.getItem() instanceof SmallLoliPickaxeItem
                && Factorial.level(stack) >= 4) {
            cir.setReturnValue(stack);
        }
    }
}
