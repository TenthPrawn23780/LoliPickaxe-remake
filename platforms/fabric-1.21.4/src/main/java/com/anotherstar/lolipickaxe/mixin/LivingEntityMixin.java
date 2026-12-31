package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.util.DropCapture;

import com.anotherstar.lolipickaxe.bridge.Event;
import com.anotherstar.lolipickaxe.bridge.EventBus;
import com.anotherstar.lolipickaxe.bridge.LivingAttackEvent;
import com.anotherstar.lolipickaxe.bridge.LivingDamageEvent;
import com.anotherstar.lolipickaxe.bridge.LivingDeathEvent;
import com.anotherstar.lolipickaxe.bridge.LivingDropsEvent;
import com.anotherstar.lolipickaxe.bridge.LivingEvent;
import com.anotherstar.lolipickaxe.bridge.LivingHealEvent;
import com.anotherstar.lolipickaxe.bridge.LivingHurtEvent;
import com.anotherstar.lolipickaxe.bridge.MobEffectEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 伤害/死亡/回血/状态/掉落事件触发点，语义对齐 Forge 版。 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    /** 1.21.4：LivingEntity#hurt 拆为 hurtServer(ServerLevel, ...)，客户端只走 hurtClient。 */
    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void loli$livingAttack(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        LivingAttackEvent event = new LivingAttackEvent(self, source, amount);
        EventBus.post(event);
        if (event.isCanceled()) cir.setReturnValue(false);
    }

    @Redirect(method = "hurtServer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;actuallyHurt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private void loli$livingHurt(LivingEntity self, ServerLevel level, DamageSource source, float amount) {
        LivingHurtEvent hurt = new LivingHurtEvent(self, source, amount);
        EventBus.post(hurt);
        if (hurt.isCanceled()) return;
        LivingDamageEvent damage = new LivingDamageEvent(self, source, hurt.getAmount());
        EventBus.post(damage);
        if (damage.isCanceled()) return;
        float finalAmount = damage.getAmount();
        if (Float.isNaN(finalAmount) || finalAmount < 0.0F) finalAmount = 0.0F;
        if (finalAmount > Float.MAX_VALUE) finalAmount = Float.MAX_VALUE;
        ((LivingEntityInvoker) self).loli$actuallyHurt(level, source, finalAmount);
    }

    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void loli$livingDeath(DamageSource source, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        LivingDeathEvent event = new LivingDeathEvent(self, source);
        EventBus.post(event);
        if (event.isCanceled()) ci.cancel();
    }

    @Inject(method = "heal", at = @At("HEAD"), cancellable = true)
    private void loli$livingHeal(float amount, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        LivingHealEvent event = new LivingHealEvent(self, amount);
        EventBus.post(event);
        if (event.isCanceled()) ci.cancel();
    }

    @Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"), cancellable = true)
    private void loli$effectApplicable(MobEffectInstance effect, Entity source, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        MobEffectEvent.Applicable event = new MobEffectEvent.Applicable(self, effect);
        EventBus.post(event);
        if (event.getResult() == Event.Result.DENY) cir.setReturnValue(false);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void loli$livingTick(CallbackInfo ci) {
        EventBus.post(new LivingEvent.LivingTickEvent((LivingEntity) (Object) this));
    }

    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"))
    private void loli$dropsStart(ServerLevel level, DamageSource source, CallbackInfo ci) {
        DropCapture.DROPS.set(new ArrayList<>());
    }

    @Inject(method = "dropAllDeathLoot", at = @At("TAIL"))
    private void loli$dropsEnd(ServerLevel level, DamageSource source, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        List<ItemEntity> drops = DropCapture.DROPS.get();
        DropCapture.DROPS.remove();
        if (drops == null) return;
        Set<ItemEntity> before = new HashSet<>(drops);
        EventBus.post(new LivingDropsEvent(self, drops));
        for (ItemEntity entity : before) {
            if (!drops.contains(entity)) entity.discard();
        }
        for (ItemEntity entity : drops) {
            if (!before.contains(entity) && !entity.isRemoved()) self.level().addFreshEntity(entity);
        }
    }
}
