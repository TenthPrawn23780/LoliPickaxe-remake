package com.anotherstar.lolipickaxe.combat;

import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.resources.ResourceKey;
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
 * 绝对防御核心：每 tick 对账虚拟引擎快照、恢复受保护玩家状态。
 * 平台无关，Forge/Fabric/NeoForge 的事件层只需调用 {@link #tick(MinecraftServer)}。
 */
public final class DefenseCore {

    private DefenseCore() {}

    /** 最近一次看到的受保护实体位置；即使实体从服务器列表被抹掉，也能按 UUID 找回来或重建。 */
    private record Watch(ResourceKey<Level> dimension, double x, double y, double z,
                         float yaw, float pitch, boolean player) {}
    private static final Map<UUID, Watch> WATCHED = new HashMap<>();
    private static final Map<UUID, Boolean> WAS_FLYING = new HashMap<>();
    /** 受保护玩家身上的萝莉快照，专门应对延迟 purge/强制掉落。 */
    private static final Map<UUID, List<ItemStack>> LOLI_SNAPSHOT = new HashMap<>();
    private static final Map<UUID, Integer> RESTORE_AT = new HashMap<>();
    private static volatile long lastProtectLog;

        /** 平台无关的绝对防御 tick 核心；Forge/Fabric 各自在自己的服务端 tick 里调用。 */
    public static void tick(MinecraftServer server) {
        if (server == null) return;
        java.util.Set<UUID> protectedPlayers = new java.util.HashSet<>();
        java.util.Set<UUID> onlineIds = new java.util.HashSet<>();

        // 单次遍历：一次实时判定，同时刷新虚拟引擎快照并完成恢复。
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

            LoliHealthSink.enforce(player);
            boolean wasRemoved = player.isRemoved();
            // 真实血量必须绕过虚拟读层，否则永远判定为“满血”而漏掉恢复。
            boolean wasDead = player.deathTime > 0 || player.isDeadOrDying()
                    || Execution.readHealthRaw(player) <= 0.0F;
            if (wasDead || player.isRemoved()) {
                long now = System.currentTimeMillis();
                if (now - lastProtectLog > 5000L) {
                    lastProtectLog = now;
                    System.out.println("[LoliPickaxe] protect restore: raw=" + Execution.readHealthRaw(player)
                            + " max=" + player.getMaxHealth()
                            + " deathTime=" + player.deathTime + " removed=" + player.isRemoved()
                            + " health=" + player.getHealth());
                }
            }

            // 最大生命：只清理实际存在的修正，避免每 tick 无谓分配。
            var maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
            if (maxHealth != null && (maxHealth.getBaseValue() < 20.0D || !maxHealth.getModifiers().isEmpty())) {
                for (var modifier : java.util.List.copyOf(maxHealth.getModifiers())) {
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
            // 直接清掉外部写入的死亡/移除字段，保证服务端始终认为玩家存活。
            player.deathTime = 0;
            player.hurtTime = 0;
            Execution.clearRemoved(player);
            // 记录一次确认正常的生命状态，供最小修复使用。
            com.anotherstar.lolipickaxe.combat.LoliRuntime.rememberHealthy(id,
                    Execution.readHealthRaw(player), player.getMaxHealth(), player.level().getGameTime());

            if (wasRemoved && player.connection != null && level.getEntity(player.getId()) == null) {
                // 只在服务端实体索引里真的找不到时才补一次，避免重复生成包打乱客户端实体。
                if (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel)) continue;
                net.minecraft.server.level.ServerEntity tracker = new net.minecraft.server.level.ServerEntity(
                        serverLevel, player, 10, true, ignored -> { });
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundAddEntityPacket(player, tracker));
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

        // 离线/失去保护的玩家从快照里移除，避免残留判定。
        VirtualEngine.serverRetain(onlineIds);
        // 保护资格独立生命周期：只有明确失去资格时才撤销，一次检查失败不撤销。
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            UUID id = player.getUUID();
            if (!Protection.isProtectedExact(player)) {
                com.anotherstar.lolipickaxe.combat.LoliProtectionRegistry.revoke(id);
            }
        }
        WATCHED.entrySet().removeIf(entry -> entry.getValue().player()
                && !protectedPlayers.contains(entry.getKey()));
        WAS_FLYING.keySet().removeIf(id -> !protectedPlayers.contains(id));
        LOLI_SNAPSHOT.keySet().removeIf(id -> !protectedPlayers.contains(id));
        RESTORE_AT.keySet().removeIf(id -> !protectedPlayers.contains(id));

        // 看门狗：服务器实体列表被外部清掉时按 UUID 恢复；只处理受保护玩家。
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

    /*
     * 这里刻意不接管 PlayerInteractEvent 的取消状态。
     *
     * 本模组自己的挖掘/范围攻击处理器已经带 receiveCanceled = true，外部取消不会阻止它们；
     * 而在这里无条件 setCanceled(false) 会把「我们自己刚取消掉的事件」重新放行，
     * 导致原版逻辑再跑一遍：左键双倍破坏、蹲下右键双倍范围攻击。
     */

    /** 被攻击/延迟 purge 后，记录需要核对的萝莉快照。 */
    public static void markRestore(ServerPlayer player) {
        if (player == null) return;
        LOLI_SNAPSHOT.put(player.getUUID(), snapshotLolis(player));
        RESTORE_AT.put(player.getUUID(), player.tickCount + 10);
    }

    private static List<ItemStack> snapshotLolis(ServerPlayer player) {
        List<ItemStack> list = new ArrayList<>();
        for (ItemStack stack : com.anotherstar.lolipickaxe.api.LoliSnapshotHolder.findPickaxes(player)) {
            if (!stack.isEmpty()) list.add(stack.copy());
        }
        return list;
    }

    private static void revive(Entity entity) {
        if (entity.isRemoved()) {
            com.anotherstar.lolipickaxe.combat.Execution.unsetRemoved(entity);
        }
        if (entity instanceof ServerPlayer player
                && (player.isRemoved() || player.deathTime > 0 || Execution.readHealthRaw(player) <= 0.0F)) {
            ((net.neoforged.neoforge.common.extensions.IEntityExtension) player).revive();
        }
    }
}
