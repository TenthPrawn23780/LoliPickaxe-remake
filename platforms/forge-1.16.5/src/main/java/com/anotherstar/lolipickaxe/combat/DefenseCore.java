package com.anotherstar.lolipickaxe.combat;

import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.util.RegistryKey;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.ai.attributes.ModifiableAttributeInstance;
import net.minecraft.entity.ai.attributes.AttributeModifier;

/**
 * 绝对防御核心：每 tick 对账虚拟引擎快照、恢复受保护玩家状态。
 * 平台无关，Forge/Fabric/NeoForge 的事件层只需调用 {@link #tick(MinecraftServer)}。
 */
public final class DefenseCore {

    private DefenseCore() {}

    /** 最近一次看到的受保护实体位置；即使实体从服务器列表被抹掉，也能按 UUID 找回来或重建。 */private static final class Watch {
    private final RegistryKey<World> dimension;
    private final double x;
    private final double y;
    private final double z;
    private final float yaw;
    private final float pitch;
    private final boolean player;

    public Watch(RegistryKey<World> dimension, double x, double y, double z, float yaw, float pitch, boolean player) {
        this.dimension = dimension;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
        this.player = player;
    }

    public RegistryKey<World> dimension() { return dimension; }
    public double x() { return x; }
    public double y() { return y; }
    public double z() { return z; }
    public float yaw() { return yaw; }
    public float pitch() { return pitch; }
    public boolean player() { return player; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Watch)) return false;
            Watch other = (Watch) o;
            return java.util.Objects.equals(this.dimension, other.dimension) && java.util.Objects.equals(this.x, other.x) && java.util.Objects.equals(this.y, other.y) && java.util.Objects.equals(this.z, other.z) && java.util.Objects.equals(this.yaw, other.yaw) && java.util.Objects.equals(this.pitch, other.pitch) && java.util.Objects.equals(this.player, other.player);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hashCode(this.dimension) ^ java.util.Objects.hashCode(this.x) ^ java.util.Objects.hashCode(this.y) ^ java.util.Objects.hashCode(this.z) ^ java.util.Objects.hashCode(this.yaw) ^ java.util.Objects.hashCode(this.pitch) ^ java.util.Objects.hashCode(this.player);
        }

        @Override
        public String toString() {
            return "Watch(" + "dimension=" + this.dimension + ", " + "x=" + this.x + ", " + "y=" + this.y + ", " + "z=" + this.z + ", " + "yaw=" + this.yaw + ", " + "pitch=" + this.pitch + ", " + "player=" + this.player + ")";
        }
    }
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
        for (ServerPlayerEntity player : server.getPlayerList().getPlayers()) {
            UUID id = player.getUniqueID();
            onlineIds.add(id);
            boolean guarded = Protection.isProtectedExact(player);
            VirtualEngine.serverRefresh(player, guarded);
            if (!guarded) continue;

            protectedPlayers.add(id);
            ServerWorld level = player.getServerWorld();
            WATCHED.put(id, new Watch(level.getDimensionKey(),
                    player.getPosX(), player.getPosY(), player.getPosZ(), player.rotationYaw, player.rotationPitch, true));

            LoliHealthSink.enforce(player);
            boolean wasRemoved = player.removed;
            // 真实血量必须绕过虚拟读层，否则永远判定为“满血”而漏掉恢复。
            boolean wasDead = player.deathTime > 0 || !player.isAlive()
                    || Execution.readHealthRaw(player) <= 0.0F;
            if (wasDead || player.removed) {
                long now = System.currentTimeMillis();
                if (now - lastProtectLog > 5000L) {
                    lastProtectLog = now;
                    System.out.println("[LoliPickaxe] protect restore: raw=" + Execution.readHealthRaw(player)
                            + " max=" + player.getMaxHealth()
                            + " deathTime=" + player.deathTime + " removed=" + player.removed
                            + " health=" + player.getHealth());
                }
            }

            // 最大生命：只清理实际存在的修正，避免每 tick 无谓分配。
            ModifiableAttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
            if (maxHealth != null && (maxHealth.getBaseValue() < 20.0D || !maxHealth.getModifierListCopy().isEmpty())) {
                for (AttributeModifier modifier : new java.util.ArrayList<>(maxHealth.getModifierListCopy())) {
                    maxHealth.removeModifier(modifier);
                }
                if (maxHealth.getBaseValue() < 20.0D) maxHealth.setBaseValue(20.0D);
            }

            if (wasDead) {
                if (player.abilities.isFlying) WAS_FLYING.put(id, true);
                revive(player);
                Execution.reviveFields(player);
                player.deathTime = 0;
                player.setPose(net.minecraft.entity.Pose.STANDING);
                if (Boolean.TRUE.equals(WAS_FLYING.get(id)) && player.abilities.allowFlying) {
                    player.abilities.isFlying = true;
                }
            }

            player.setInvisible(false);
            player.setInvulnerable(true);
            player.noClip = false;
            player.setNoGravity(false);
            LoliCombat.keepAlive(player);
            // 直接清掉外部写入的死亡/移除字段，保证服务端始终认为玩家存活。
            player.deathTime = 0;
            player.hurtTime = 0;
            Execution.clearRemoved(player);
            // 记录一次确认正常的生命状态，供最小修复使用。
            com.anotherstar.lolipickaxe.combat.LoliRuntime.rememberHealthy(id,
                    Execution.readHealthRaw(player), player.getMaxHealth(), player.world.getGameTime());

            if (wasRemoved && player.connection != null && level.getEntityByID(player.getEntityId()) == null) {
                // 只在服务端实体索引里真的找不到时才补一次，避免重复生成包打乱客户端实体。
                player.connection.sendPacket(new net.minecraft.network.play.server.SSpawnPlayerPacket(player));
            }
            if ((player.ticksExisted % 20) == 0) {
                LOLI_SNAPSHOT.put(id, snapshotLolis(player));
            }
            Integer restoreAt = RESTORE_AT.get(id);
            if (restoreAt != null && player.ticksExisted >= restoreAt) {
                RESTORE_AT.remove(id);
                for (ItemStack stack : LOLI_SNAPSHOT.getOrDefault(id, java.util.Collections.<ItemStack>emptyList())) {
                    LoliArbiter.restoreIfMissing(player, stack);
                }
            }
        }

        // 离线/失去保护的玩家从快照里移除，避免残留判定。
        VirtualEngine.serverRetain(onlineIds);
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
            ServerPlayerEntity player = server.getPlayerList().getPlayerByUUID(entry.getKey());
            if (player == null) {
                it.remove();
                continue;
            }
            if (player.removed) Execution.unsetRemoved(player);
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
    public static void markRestore(ServerPlayerEntity player) {
        if (player == null) return;
        LOLI_SNAPSHOT.put(player.getUniqueID(), snapshotLolis(player));
        RESTORE_AT.put(player.getUniqueID(), player.ticksExisted + 10);
    }

    private static List<ItemStack> snapshotLolis(ServerPlayerEntity player) {
        List<ItemStack> list = new ArrayList<>();
        for (ItemStack stack : com.anotherstar.lolipickaxe.api.LoliSnapshotHolder.findPickaxes(player)) {
            if (!stack.isEmpty()) list.add(stack.copy());
        }
        return list;
    }

    private static void revive(Entity entity) {
        if (entity.removed) {
            com.anotherstar.lolipickaxe.combat.Execution.unsetRemoved(entity);
        }
        if (entity instanceof ServerPlayerEntity) {
            ServerPlayerEntity player = (ServerPlayerEntity) entity;
            if (player.removed || player.deathTime > 0 || Execution.readHealthRaw(player) <= 0.0F) {
                // 1.16.5 没有 Player#reviveCaps()，用 Forge 的 IForgeEntity#revive()。
                ((net.minecraftforge.common.extensions.IForgeEntity) player).revive();
            }
        }
    }
}
