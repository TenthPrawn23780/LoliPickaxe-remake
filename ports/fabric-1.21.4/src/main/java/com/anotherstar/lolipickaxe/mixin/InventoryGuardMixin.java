package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.Protection;
import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 绝对防御：死亡/外部强制的 dropAll、clearContent 一律不执行。 */
@Mixin(Inventory.class)
public abstract class InventoryGuardMixin {

    @Inject(method = "dropAll", at = @At("HEAD"), cancellable = true)
    private void loli$blockDropAll(CallbackInfo ci) {
        Inventory self = (Inventory) (Object) this;
        if (self.player != null && !LoliArbiter.allowInventoryClear(self.player)) ci.cancel();
    }

    @Inject(method = "clearContent", at = @At("HEAD"), cancellable = true)
    private void loli$blockClear(CallbackInfo ci) {
        Inventory self = (Inventory) (Object) this;
        if (self.player != null && !LoliArbiter.allowInventoryClear(self.player)) ci.cancel();
    }
}
