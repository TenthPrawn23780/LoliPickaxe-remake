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

/** 客户端左键与界面：等价 Forge 的 InputEvent / ScreenEvent.Opening。 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

    /**
     * 左键：液体优先（对应 1.20.1 的 InputEvent.MouseButton.Pre），
     * 其余交给完全体攻击与范围攻击的原有判定。
     */
    @Inject(method = "tick", at = @At("TAIL"))
    private void loli$protectDeathScreen(CallbackInfo ci) {
        ClientProtectionGuard.tick((Minecraft) (Object) this);
    }

    @Inject(method = "startAttack", at = @At("HEAD"))
    private void loli$startAttack(CallbackInfoReturnable<Boolean> cir) {
        if (ClientFluidMining.onMousePress()) return;
        ClientUltimateAttack.onMouse();
        ClientAreaAttack.onAttack();
    }
}
