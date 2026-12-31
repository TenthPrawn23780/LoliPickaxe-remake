package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.bridge.SubscribeEvent;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 常驻加成：登录/重生/切维度同步飞行能力，登出清理状态（主工程对应 CommonEvents +
 * PassiveBonusEvents 的生命周期部分）。核心每 tick 加成在 LoliGameplayEvents。
 */
public final class PassiveBonusEvents {

    private static final String FLIGHT_TAG = "LoliPickaxeFlight";
    private static final Map<UUID, Boolean> WAS_FLYING = new ConcurrentHashMap<>();

    private PassiveBonusEvents() {}

    /** 玩家每 tick 的飞行能力同步，走与 LoliGameplayEvents 相同的判定。 */
    public static void onPlayerTick(Player player) {
        if (player.level().isClientSide()) return;
        applyFlight(player);
    }

    private static void applyFlight(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        if (player.isCreative() || player.isSpectator()) {
            WAS_FLYING.put(player.getUUID(), player.getAbilities().flying);
            return;
        }
        boolean hasFly = com.anotherstar.lolipickaxe.config.LoliConfig.flyEnabled
                && LoliGameplayEvents.hasFlightUpgrade(player);
        var abilities = player.getAbilities();
        var data = com.anotherstar.lolipickaxe.util.Compat.persistentData(player);
        boolean owned = data.getBoolean(FLIGHT_TAG);
        if (hasFly) {
            boolean sync = false;
            if (!abilities.mayfly) {
                abilities.mayfly = true;
                sync = true;
            }
            if (sync || player.tickCount % 20 == 0) serverPlayer.onUpdateAbilities();
            data.putBoolean(FLIGHT_TAG, true);
        } else if (owned) {
            abilities.mayfly = false;
            abilities.flying = false;
            data.putBoolean(FLIGHT_TAG, false);
            serverPlayer.onUpdateAbilities();
        }
        WAS_FLYING.put(player.getUUID(), abilities.flying);
    }

    public static void register() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            Player p = handler.player;
            applyFlight(p);
            if (p instanceof ServerPlayer sp) sp.onUpdateAbilities();
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            applyFlight(newPlayer);
            newPlayer.onUpdateAbilities();
        });
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
            applyFlight(newPlayer);
            newPlayer.onUpdateAbilities();
        });
        // 切维度后重新同步飞行能力（对应源本 onChangeDimension）。
        net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents
                .AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> {
                    applyFlight(player);
                    if (player instanceof ServerPlayer) ((ServerPlayer) player).onUpdateAbilities();
                });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID id = handler.player.getUUID();
            WAS_FLYING.remove(id);
            HeldLoliEvents.forget(id);
        });
    }
}
