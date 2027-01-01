package com.anotherstar.lolipickaxe.mixin.client;

import com.anotherstar.lolipickaxe.client.ClientAreaAttack;
import com.anotherstar.lolipickaxe.client.ClientFluidMining;
import com.anotherstar.lolipickaxe.client.ClientUltimateAttack;
import com.anotherstar.lolipickaxe.client.ClientProtectionGuard;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 客户端左键：等价 Forge InputEvent（攻击键触发）。 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void loli$protectDeathScreen(CallbackInfo ci) {
        ClientProtectionGuard.tick((Minecraft) (Object) this);
    }

    @Inject(method = "startAttack", at = @At("HEAD"))
    private void loli$startAttack(CallbackInfoReturnable<Boolean> cir) {
        ClientAreaAttack.onAttack();
        ClientFluidMining.onAttack();
        ClientUltimateAttack.onAttack();
    }
}
