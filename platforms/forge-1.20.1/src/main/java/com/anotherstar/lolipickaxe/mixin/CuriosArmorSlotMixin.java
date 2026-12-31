package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.CurseRules;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Curios 容器里的盔甲槽（CuriosContainer / CuriosContainerV2 的匿名槽位）：
 * 原版只拦了 InventoryMenu$1，Curios 自己又检查了一遍绑定诅咒，这里同步放行。
 * @Pseudo：未安装 Curios 时目标类不存在，Mixin 会自动跳过本 Mixin，不影响独立运行。
 */
@Pseudo
@Mixin(targets = {
        "top.theillusivec4.curios.common.inventory.container.CuriosContainer$1",
        "top.theillusivec4.curios.common.inventory.container.CuriosContainerV2$1"
})
public abstract class CuriosArmorSlotMixin {

    // Curios 是外部模组，Mixin AP 无法为它生成 refmap 条目；直接写生产环境 SRG 名 m_8010_
    //（Slot.mayPickup）并关闭 remap。require = 0：万一未来 Curios 改动方法名，只告警不崩溃。
    @Inject(method = "m_8010_", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void loli$allowCuriosArmorPickup(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (player == null) return;
        if (!CurseRules.ignoresBindingCurse(player)) return;
        Slot self = (Slot) (Object) this;
        ItemStack stack = self.getItem();
        if (stack.isEmpty()) return;
        if (EnchantmentHelper.hasBindingCurse(stack)) {
            cir.setReturnValue(true);
        }
    }
}
