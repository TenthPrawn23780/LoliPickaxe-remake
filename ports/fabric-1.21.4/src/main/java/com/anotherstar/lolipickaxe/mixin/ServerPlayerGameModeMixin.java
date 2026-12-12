package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.bridge.EventBus;
import com.anotherstar.lolipickaxe.bridge.PlayerInteractEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 服务端左键方块：触发 Forge 同名 LeftClickBlock 事件（用于瞬破基岩等）。 */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {

    /**
     * player 字段的 obf 名在 1.20.1/1.21.1/1.21.4 各不相同，refmap 又不生成
     * @Shadow 字段映射，改用反射按类型查找并缓存；只在左键方块的调用路径使用。
     */
    private static java.lang.reflect.Field playerField;
    private ServerPlayer playerOf(ServerPlayerGameMode self) {
        if (playerField == null) {
            try {
                for (java.lang.reflect.Field f : ServerPlayerGameMode.class.getDeclaredFields()) {
                    if (f.getType() == ServerPlayer.class) {
                        f.setAccessible(true); playerField = f; break;
                    }
                }
            } catch (Throwable ignored) { }
        }
        if (playerField == null) return null;
        try { return (ServerPlayer) playerField.get(self); }
        catch (IllegalAccessException e) { return null; }
    }

    @Inject(method = "handleBlockBreakAction", at = @At("HEAD"), cancellable = true)
    private void loli$leftClickBlock(BlockPos pos, ServerboundPlayerActionPacket.Action action,
                                     Direction direction, int maxY, int sequence, CallbackInfo ci) {
        if (action != ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK) return;
        ServerPlayer player = playerOf((ServerPlayerGameMode) (Object) this);
        if (player == null || player.level().isClientSide()) return;
        PlayerInteractEvent.LeftClickBlock event = new PlayerInteractEvent.LeftClickBlock(
                player, InteractionHand.MAIN_HAND, pos, player.getMainHandItem());
        EventBus.post(event);
        if (event.isCanceled()) ci.cancel();
    }
}
