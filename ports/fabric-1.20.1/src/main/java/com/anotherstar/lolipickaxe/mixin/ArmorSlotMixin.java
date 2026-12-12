package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.CurseRules;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 槽位拾取拦截：持有阶乘萝莉时无视绑定诅咒，允许正常取下被诅咒装备。
 *
 * <p>注入目标是父类 {@link Slot} 而不是 InventoryMenu$1 匿名子类——
 * 匿名类没有覆写 mayPickup，注入到子类会因找不到目标方法而崩溃。
 * 这里通过「物品是否带绑定诅咒」判断，效果等价。</p>
 */
@Mixin(Slot.class)
public abstract class ArmorSlotMixin {

    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void loli$allowPickup(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (player == null) return;
        if (!CurseRules.ignoresBindingCurse(player)) return;
        Slot self = (Slot) (Object) this;
        if (self.getItem().isEmpty()) return;
        // 只有带绑定诅咒的物品才需要放行；其余保持原版判定。
        if (net.minecraft.world.item.enchantment.EnchantmentHelper.hasBindingCurse(self.getItem())) {
            cir.setReturnValue(true);
        }
    }
}
