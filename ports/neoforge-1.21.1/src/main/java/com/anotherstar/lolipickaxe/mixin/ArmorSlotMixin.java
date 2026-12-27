package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.CurseRules;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 槽位拾取拦截：持有阶乘萝莉时无视绑定诅咒，允许正常取下被诅咒装备。
 * 注入父类 Slot（匿名子类 InventoryMenu$1 没有覆写 mayPickup，注入子类会找不到目标崩溃）。 */
@Mixin(targets = "net.minecraft.world.inventory.InventoryMenu$1")
public abstract class ArmorSlotMixin {

    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void loli$allowPickup(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (player == null) return;
        if (!CurseRules.ignoresBindingCurse(player)) return;
        Slot self = (Slot) (Object) this;
        if (self.getItem().isEmpty()) return;
        // 只有带绑定诅咒的物品才需要放行；其余保持原版判定。
        // 1.21.1 移除了 EnchantmentHelper.hasBindingCurse：从物品附魔组件直接查绑定诅咒。
        var enchants = self.getItem().getEnchantments();
        if (enchants.keySet().stream().anyMatch(h -> h.is(
                net.minecraft.world.item.enchantment.Enchantments.BINDING_CURSE))) {
            cir.setReturnValue(true);
        }
    }
}
