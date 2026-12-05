package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.ability.Factorial;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

/**
 * 六级阶乘集合的 clear 免疫：在物品层拦截清理，不监听命令。
 * 只跳过该物品本身，其它物品照常被清空，不会复制。
 */
@Mixin(ContainerHelper.class)
public class ContainerHelperMixin {

    @Inject(method = "clearOrCountMatchingItems(Lnet/minecraft/world/item/ItemStack;Ljava/util/function/Predicate;IZ)I",
            at = @At("HEAD"), cancellable = true)
    private static void loli$protectTierSix(ItemStack stack, Predicate<ItemStack> predicate, int maxCount,
                                            boolean countOnly, CallbackInfoReturnable<Integer> cir) {
        if (stack != null && !stack.isEmpty()
                && stack.getItem() instanceof SmallLoliPickaxeItem
                && Factorial.level(stack) >= 4) {
            cir.setReturnValue(0);
        }
    }
}
