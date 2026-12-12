package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.Protection;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.play.ServerPlayNetHandler;
import net.minecraft.network.play.client.CPlayerPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 受保护玩家即使被外部标记死亡，移动包也先恢复状态再处理。
 *
 * <p>1.16.5 里移动包是 {@code CPlayerPacket}，处理入口是
 * {@code ServerPlayNetHandler#processPlayer}；穿墙标记字段叫 {@code noClip}。</p>
 */
@Mixin(ServerPlayNetHandler.class)
public abstract class ServerMovementMixin {

    @Shadow public ServerPlayerEntity player;

    @Inject(method = "processPlayer", at = @At("HEAD"))
    private void loli$allowProtectedMove(CPlayerPacket packet, CallbackInfo ci) {
        ServerPlayerEntity self = this.player;
        if (self == null || !Protection.isProtected(self)) return;
        // 只有真的被标记死亡/移除时才修复，避免每个移动包都重写血量与能力。
        if (!self.removed && self.deathTime == 0 && !self.isDeadOrDying()) {
            if (self.noClip) self.noClip = false;
            return;
        }
        com.anotherstar.lolipickaxe.combat.Execution.reviveFields(self);
        self.noClip = false;
    }
}
