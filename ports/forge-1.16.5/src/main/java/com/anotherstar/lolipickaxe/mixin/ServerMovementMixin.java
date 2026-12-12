package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.Protection;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 受保护玩家即使被外部标记死亡，移动包也先恢复状态再处理。 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerMovementMixin {

    @Inject(method = "handleMovePlayer", at = @At("HEAD"))
    private void loli$allowProtectedMove(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        ServerGamePacketListenerImpl self = (ServerGamePacketListenerImpl) (Object) this;
        ServerPlayerEntity player = self.player;
        if (player == null || !Protection.isProtected(player)) return;
        // 只有真的被标记死亡/移除时才修复，避免每个移动包都重写血量与能力。
        if (!player.removed && player.deathTime == 0 && !player.isDeadOrDying()) {
            if (player.noPhysics) player.noPhysics = false;
            return;
        }
        com.anotherstar.lolipickaxe.combat.Execution.reviveFields(player);
        player.noPhysics = false;
    }
}
