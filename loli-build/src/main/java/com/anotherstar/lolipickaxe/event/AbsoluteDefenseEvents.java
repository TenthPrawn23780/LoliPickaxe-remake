package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.combat.Protection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import com.anotherstar.lolipickaxe.registry.ModEntities;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 绝对防御的每 tick 兜底：外部模组即使绕过事件/直接 setRemoved，也在这里复活并恢复状态。
 * 只处理受保护的在线玩家与萝莉实体，数量极少；每 5 tick 一次。
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class AbsoluteDefenseEvents {

    private AbsoluteDefenseEvents() {}

    /** 最近一次看到的受保护实体位置；即使实体从服务器列表被抹掉，也能按 UUID 找回来或重建。 */
    private record Watch(ResourceKey<Level> dimension, double x, double y, double z,
                         float yaw, float pitch, boolean player) {}
    private static final Map<UUID, Watch> WATCHED = new HashMap<>();

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        java.util.Set<UUID> protectedPlayers = new java.util.HashSet<>();
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (ServerPlayer player : level.players()) {
                if (!Protection.isProtected(player)) continue;
                protectedPlayers.add(player.getUUID());
                WATCHED.put(player.getUUID(), new Watch(level.dimension(),
                        player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot(), true));
                boolean wasRemoved = player.isRemoved();
                revive(player);
                player.setInvisible(false);
                // 被外部清掉碰撞/进入 noPhysics 时恢复，避免穿墙和“实体消失”。
                player.noPhysics = false;
                player.setNoGravity(false);
                if (player.deathTime > 0 || player.isDeadOrDying()) {
                    player.deathTime = 0;
                    player.setPose(net.minecraft.world.entity.Pose.STANDING);
                }
                if (wasRemoved && player.connection != null) {
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundAddPlayerPacket(player));
                }
                if ((player.tickCount % 20) == 0 && player.inventoryMenu != null) {
                    player.inventoryMenu.broadcastChanges();
                }
                var maxHealth = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (maxHealth != null && maxHealth.getValue() < 20.0D) maxHealth.setBaseValue(20.0D);
                LoliCombat.keepAlive(player);
            }
            for (LoliEntity loli : level.getEntitiesOfClass(LoliEntity.class, new net.minecraft.world.phys.AABB(
                    -3.0E7D, level.getMinBuildHeight() - 64, -3.0E7D,
                    3.0E7D, level.getMaxBuildHeight() + 64, 3.0E7D))) {
                WATCHED.put(loli.getUUID(), new Watch(level.dimension(),
                        loli.getX(), loli.getY(), loli.getZ(), loli.getYRot(), loli.getXRot(), false));
                revive(loli);
                loli.setInvisible(false);
            }
        }

        // 只保留当前仍受萝莉保护的玩家；失去萝莉后立即退出看门狗，避免影响普通玩家。
        WATCHED.entrySet().removeIf(entry -> entry.getValue().player()
                && !protectedPlayers.contains(entry.getKey()));
        // 看门狗：服务器实体列表被外部清掉时，按 UUID/最后坐标恢复；只处理受保护萝莉/持有者。
        if (WATCHED.isEmpty()) return;
        Iterator<Map.Entry<UUID, Watch>> it = WATCHED.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Watch> entry = it.next();
            UUID id = entry.getKey();
            Watch watch = entry.getValue();
            ServerLevel level = event.getServer().getLevel(watch.dimension());
            if (level == null) continue;
            if (watch.player()) {
                ServerPlayer player = event.getServer().getPlayerList().getPlayer(id);
                if (player == null) { it.remove(); continue; }
                if (player.isRemoved()) com.anotherstar.lolipickaxe.combat.Execution.unsetRemoved(player);
                if (player.connection != null && player.level().getEntity(player.getId()) == null) {
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundAddPlayerPacket(player));
                }
            } else {
                if (!level.isLoaded(net.minecraft.core.BlockPos.containing(watch.x(), watch.y(), watch.z()))) continue;
                if (level.getEntity(id) != null) continue;
                LoliEntity reborn = ModEntities.LOLI.get().create(level);
                if (reborn == null) continue;
                reborn.moveTo(watch.x(), watch.y(), watch.z(), watch.yaw(), watch.pitch());
                reborn.setYHeadRot(watch.yaw());
                reborn.setPersistenceRequired();
                level.addFreshEntity(reborn);
                WATCHED.put(reborn.getUUID(), new Watch(level.dimension(),
                        watch.x(), watch.y(), watch.z(), watch.yaw(), watch.pitch(), false));
                it.remove();
            }
        }
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST, receiveCanceled = true)
    public static void onRightClickBlock(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && Protection.isProtected(player)) event.setCanceled(false);
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST, receiveCanceled = true)
    public static void onRightClickItem(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer player && Protection.isProtected(player)) event.setCanceled(false);
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST, receiveCanceled = true)
    public static void onLeftClickBlock(net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && Protection.isProtected(player)) event.setCanceled(false);
    }

    private static void revive(Entity entity) {
        if (entity.isRemoved()) {
            com.anotherstar.lolipickaxe.combat.Execution.unsetRemoved(entity);
        }
        if (entity instanceof ServerPlayer player && player.isDeadOrDying()) {
            player.reviveCaps();
        }
    }
}
