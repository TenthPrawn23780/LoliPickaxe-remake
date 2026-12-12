package com.anotherstar.lolipickaxe.mixin.client;

import com.anotherstar.lolipickaxe.client.ClientAreaAttack;
import com.anotherstar.lolipickaxe.client.ClientFluidMining;
import com.anotherstar.lolipickaxe.client.ClientUltimateAttack;
import com.anotherstar.lolipickaxe.client.ClientGuardEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 客户端左键：等价 Forge InputEvent（攻击键触发）。 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

    @Inject(method = "startAttack", at = @At("HEAD"))
    private void loli$startAttack(CallbackInfoReturnable<Boolean> cir) {
        ClientAreaAttack.onAttack();
        ClientFluidMining.onAttack();
        ClientUltimateAttack.onAttack();
    }

    /** 氪金萝莉持有者不弹死亡界面（等价 Forge ScreenEvent.Opening 取消）。 */
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void loli$noDeathScreen(Screen screen, CallbackInfo ci) {
        if (screen instanceof DeathScreen && ClientGuardEvents.shouldBlockDeathScreen((DeathScreen) screen)) {
            ci.cancel();
        }
    }
}
