package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.HopperTileEntity;
import net.minecraft.util.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 四级起：萝莉不能被漏斗吸入/转移。
 *
 * <p>1.16.5 的容器接口是 {@code IInventory}（1.20 叫 {@code Container}），
 * 漏斗实体是 {@code HopperTileEntity}。</p>
 */
@Mixin(HopperTileEntity.class)
public abstract class HopperBlockEntityMixin {

    @Inject(method = "tryMoveInItem", at = @At("HEAD"), cancellable = true, require = 0)
    private static void loli$blockHopper(IInventory source, IInventory destination, ItemStack stack,
                                         int slot, Direction direction,
                                         CallbackInfoReturnable<ItemStack> cir) {
        if (stack != null && !stack.isEmpty()
                && stack.getItem() instanceof SmallLoliPickaxeItem
                && Factorial.level(stack) >= 4) {
            cir.setReturnValue(stack);
        }
    }
}
