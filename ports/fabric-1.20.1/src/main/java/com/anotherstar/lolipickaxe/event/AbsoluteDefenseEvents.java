package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.combat.Execution;
import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.combat.Protection;
import com.anotherstar.lolipickaxe.combat.VirtualEngine;
import com.anotherstar.lolipickaxe.bridge.SubscribeEvent;
import com.anotherstar.lolipickaxe.bridge.TickEvent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 绝对防御的每 tick 兜底（主工程 event/AbsoluteDefenseEvents 的 Fabric 对应实现）。
 *
 * <p>核心：每 tick 对每位玩家执行一次 {@code Protection.isProtectedExact} +
 * {@code VirtualEngine.serverRefresh}，这是整个读取层的唯一状态源。
 * 攻击/防御强度依赖这里不能漏。</p>
 */
public final class AbsoluteDefenseEvents {

    private AbsoluteDefenseEvents() {}

    private record Watch(ResourceKey<Level> dimension, double x, double y, double z,
                         float yaw, float pitch, boolean player) {}
    private static final Map<UUID, Watch> WATCHED = new HashMap<>();
    private static final Map<UUID, Boolean> WAS_FLYING = new HashMap<>();
    private static final Map<UUID, List<ItemStack>> LOLI_SNAPSHOT = new HashMap<>();
    private static final Map<UUID, Integer> RESTORE_AT = new HashMap<>();

    /** HIGHEST 优先级，每 tick 单次；ServerTickEvents.END_SERVER_TICK 由 CombatBootstrap 注册。 */
    @SubscribeEvent(priority = com.anotherstar.lolipickaxe.bridge.EventPriority.HIGHEST)
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.server;
        if (server == null) return;
        Set<UUID> protectedPlayers = new HashSet<>();
        Set<UUID> onlineIds = new HashSet<>();

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            UUID id = player.getUUID();
            onlineIds.add(id);
            boolean guarded = Protection.isProtectedExact(player);
            VirtualEngine.serverRefresh(player, guarded);
            if (!guarded) continue;

            protectedPlayers.add(id);
            ServerLevel level = player.serverLevel();
            WATCHED.put(id, new Watch(level.dimension(),
                    player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot(), true));

            boolean wasRemoved = player.isRemoved();
            // 真实血量必须绕过虚拟读层，否则永远判定为“满血”而漏掉恢复。
            boolean wasDead = player.deathTime > 0 || player.isDeadOrDying()
                    || Execution.readHealthRaw(player) <= 0.0F;

            var maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
            if (maxHealth != null && (maxHealth.getBaseValue() < 20.0D || !maxHealth.getModifiers().isEmpty())) {
                for (var modifier : List.copyOf(maxHealth.getModifiers())) {
                    maxHealth.removeModifier(modifier);
                }
                if (maxHealth.getBaseValue() < 20.0D) maxHealth.setBaseValue(20.0D);
            }

            if (wasDead) {
                if (player.getAbilities().flying) WAS_FLYING.put(id, true);
                revive(player);
                Execution.reviveFields(player);
                player.deathTime = 0;
                player.setPose(net.minecraft.world.entity.Pose.STANDING);
                if (Boolean.TRUE.equals(WAS_FLYING.get(id)) && player.getAbilities().mayfly) {
                    player.getAbilities().flying = true;
                }
            }

            player.setInvisible(false);
            player.setInvulnerable(true);
            player.noPhysics = false;
            player.setNoGravity(false);
            LoliCombat.keepAlive(player);

            if (wasRemoved && player.connection != null && level.getEntity(player.getId()) == null) {
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundAddPlayerPacket(player));
            }
            if ((player.tickCount % 20) == 0) {
                LOLI_SNAPSHOT.put(id, snapshotLolis(player));
            }
            Integer restoreAt = RESTORE_AT.get(id);
            if (restoreAt != null && player.tickCount >= restoreAt) {
                RESTORE_AT.remove(id);
                for (ItemStack stack : LOLI_SNAPSHOT.getOrDefault(id, List.of())) {
                    LoliArbiter.restoreIfMissing(player, stack);
                }
            }
        }

        VirtualEngine.serverRetain(onlineIds);
        WATCHED.entrySet().removeIf(entry -> entry.getValue().player()
                && !protectedPlayers.contains(entry.getKey()));
        WAS_FLYING.keySet().removeIf(id -> !protectedPlayers.contains(id));
        LOLI_SNAPSHOT.keySet().removeIf(id -> !protectedPlayers.contains(id));
        RESTORE_AT.keySet().removeIf(id -> !protectedPlayers.contains(id));

        if (WATCHED.isEmpty()) return;
        Iterator<Map.Entry<UUID, Watch>> it = WATCHED.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Watch> entry = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                it.remove();
                continue;
            }
            if (player.isRemoved()) Execution.unsetRemoved(player);
        }
    }

    /** 被攻击/延迟 purge 后，记录需要核对的萝莉快照。 */
    public static void markRestore(ServerPlayer player) {
        if (player == null) return;
        LOLI_SNAPSHOT.put(player.getUUID(), snapshotLolis(player));
        RESTORE_AT.put(player.getUUID(), player.tickCount + 10);
    }

    private static List<ItemStack> snapshotLolis(ServerPlayer player) {
        List<ItemStack> list = new ArrayList<>();
        for (ItemStack stack : HeldLoliEvents.findPickaxes(player)) {
            if (!stack.isEmpty()) list.add(stack.copy());
        }
        return list;
    }

    private static void revive(Entity entity) {
        if (entity.isRemoved()) {
            Execution.unsetRemoved(entity);
        }
        if (entity instanceof ServerPlayer player
                && (player.isRemoved() || player.deathTime > 0 || Execution.readHealthRaw(player) <= 0.0F)) {
            com.anotherstar.lolipickaxe.util.Compat.reviveCaps(player);
        }
    }

    /** 注册到 Fabric END_SERVER_TICK；用 EventBus 分发以保持与主工程一致的 @SubscribeEvent 语义。 */
    public static void register() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server ->
                com.anotherstar.lolipickaxe.bridge.EventBus.post(
                        new TickEvent.ServerTickEvent(TickEvent.Phase.END, server)));
        com.anotherstar.lolipickaxe.bridge.EventBus.register(AbsoluteDefenseEvents.class);
    }
}
