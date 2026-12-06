package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.CurseRules;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 阶乘萝莉自身无视诅咒：不改写物品上的附魔，只让检查结果变成“没有”。 */
@Mixin(EnchantmentHelper.class)
public abstract class EnchantmentHelperMixin {

    @Inject(method = "hasBindingCurse", at = @At("HEAD"), cancellable = true)
    private static void loli$ignoreBindingCurse(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (CurseRules.ignoresBindingCurse(stack)) cir.setReturnValue(false);
    }

    @Inject(method = "hasVanishingCurse", at = @At("HEAD"), cancellable = true)
    private static void loli$ignoreVanishingCurse(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (CurseRules.ignoresAllCurses(stack)) cir.setReturnValue(false);
    }
}
