package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.combat.AbsoluteAttack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ServerPlayer 自己重写了 die/isInvulnerableTo，需要单独拦一层。 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerDefenseMixin {

    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void loli$blockPlayerDie(DamageSource source, CallbackInfo ci) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (!LoliArbiter.allowDie(self)) {
            LoliCombat.keepAlive(self);
            com.anotherstar.lolipickaxe.combat.Execution.reviveFields(self);
            ci.cancel();
        }
    }

    /** 1.21.4：ServerPlayer#isInvulnerableTo 增加 ServerLevel 首参。 */
    @Inject(method = "isInvulnerableTo", at = @At("HEAD"), cancellable = true)
    private void loli$blockPlayerDamage(ServerLevel level, DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (AbsoluteAttack.isCondemned(self.getUUID())) {
            cir.setReturnValue(false);
            return;
        }
        if (com.anotherstar.lolipickaxe.combat.VirtualEngine.readProtected(self)
                && !com.anotherstar.lolipickaxe.combat.HealthGuard.isForceKilling(self)) {
            cir.setReturnValue(true);
        }
    }
}
