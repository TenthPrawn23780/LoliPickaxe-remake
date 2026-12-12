package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.combat.AbsoluteAttack;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ServerPlayerEntity 自己重写了 die/isInvulnerableTo，需要单独拦一层。 */
@Mixin(ServerPlayerEntity.class)
public abstract class ServerPlayerDefenseMixin {

    @Inject(method = "onDeath", at = @At("HEAD"), cancellable = true)
    private void loli$blockPlayerDie(DamageSource source, CallbackInfo ci) {
        ServerPlayerEntity self = (ServerPlayerEntity) (Object) this;
        if (!LoliArbiter.allowDie(self)) {
            LoliCombat.keepAlive(self);
            com.anotherstar.lolipickaxe.combat.Execution.reviveFields(self);
            ci.cancel();
        }
    }

    @Inject(method = "isInvulnerableTo", at = @At("HEAD"), cancellable = true)
    private void loli$blockPlayerDamage(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        ServerPlayerEntity self = (ServerPlayerEntity) (Object) this;
        if (AbsoluteAttack.isCondemned(self.getUniqueID())) {
            cir.setReturnValue(false);
            return;
        }
        if (com.anotherstar.lolipickaxe.combat.VirtualEngine.readProtected(self)
                && !com.anotherstar.lolipickaxe.combat.HealthGuard.isForceKilling(self)) {
            cir.setReturnValue(true);
        }
    }
}
