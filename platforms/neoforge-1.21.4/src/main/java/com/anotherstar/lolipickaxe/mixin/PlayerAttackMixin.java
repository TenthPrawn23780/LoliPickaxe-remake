package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.LoliActionRegistry;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 近战攻击入口：所有萝莉镐攻击在目标防御/事件之前直接进入统一战斗管线。 */
@Mixin(Player.class)
public abstract class PlayerAttackMixin {

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void loli$attack(Entity target, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        // 每次玩家动作生成唯一编号：同一动作只结算一次。
        long actionId = LoliActionRegistry.nextActionId();
        if (LoliCombat.handleMeleeAttack(self, target, actionId)) ci.cancel();
    }
}
