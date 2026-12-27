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
 * <p>注入目标是 InventoryMenu$1 盔甲槽匿名子类：它覆写了 mayPickup，必须注入子类才能生效。</p>
 */
@Mixin(targets = "net.minecraft.world.inventory.InventoryMenu$1")
public abstract class ArmorSlotMixin {

    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void loli$allowPickup(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (player == null) return;
        // 持有阶乘萝莉即无视绑定诅咒：允许从任何槽位取下被诅咒的装备。
        // 不查附魔组件（1.21.x 的 ItemStack 附魔 API 跨小版本变动大），
        // 直接放行拾取即可达到同样效果，且不会因 API 差异崩溃。
        if (!CurseRules.ignoresBindingCurse(player)) return;
        Slot self = (Slot) (Object) this;
        if (self.getItem().isEmpty()) return;
        cir.setReturnValue(true);
    }
}
