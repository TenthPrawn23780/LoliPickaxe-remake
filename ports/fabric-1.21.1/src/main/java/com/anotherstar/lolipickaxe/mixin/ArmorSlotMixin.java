package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.CurseRules;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 玩家背包的盔甲槽：持有阶乘萝莉时无视绑定诅咒，允许正常取下。
 *
 * <p>1.21.1 的 {@code InventoryMenu$1} 匿名子类没有覆写 {@code mayPickup}，
 * 直接注入子类会因找不到目标方法而崩溃，因此注入父类 {@link Slot} 并在方法里判断：
 * 只有「带绑定诅咒」的物品才放行，其余保持原版判定，语义与源本一致。</p>
 */
@Mixin(targets = "net.minecraft.world.inventory.InventoryMenu$1")
public abstract class ArmorSlotMixin {

    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void loli$allowPickup(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (player == null) return;
        if (!CurseRules.ignoresBindingCurse(player)) return;
        Slot self = (Slot) (Object) this;
        if (self.getItem().isEmpty()) return;
        // 只有带绑定诅咒的物品才需要放行；其余保持原版判定。
        if (self.getItem().getEnchantments().keySet().stream().anyMatch(h -> h.is(net.minecraft.world.item.enchantment.Enchantments.BINDING_CURSE))) {
            cir.setReturnValue(true);
        }
    }
}
