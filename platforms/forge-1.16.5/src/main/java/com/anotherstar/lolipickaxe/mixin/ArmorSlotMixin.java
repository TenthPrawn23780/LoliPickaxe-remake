package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.CurseRules;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.container.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 玩家背包的盔甲槽：持有阶乘萝莉时无视绑定诅咒，允许正常取下。
 *
 * <p>1.20.1 可以精确注入 {@code PlayerContainer$1}（盔甲槽匿名子类），
 * 1.16.5 的盔甲槽是普通 {@code Slot} 实例、没有独立子类，因此注入父类 {@link Slot}：
 * 只有「物品带绑定诅咒 + 玩家持有阶乘萝莉」时才放行，其余判定与原版一致。</p>
 */
@Mixin(targets = "net.minecraft.inventory.container.PlayerContainer$1")
public abstract class ArmorSlotMixin {

    @Inject(method = "canTakeStack", at = @At("HEAD"), cancellable = true)
    private void loli$allowPickup(PlayerEntity player, CallbackInfoReturnable<Boolean> cir) {
        if (player == null) return;
        if (!CurseRules.ignoresBindingCurse(player)) return;
        Slot self = (Slot) (Object) this;
        if (self.getStack().isEmpty()) return;
        // 只有带绑定诅咒的物品才需要放行；其余保持原版判定。
        if (net.minecraft.enchantment.EnchantmentHelper.hasBindingCurse(self.getStack())) {
            cir.setReturnValue(true);
        }
    }
}
