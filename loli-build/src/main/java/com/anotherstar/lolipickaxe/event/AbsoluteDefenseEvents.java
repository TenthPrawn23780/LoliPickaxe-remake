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
import java.util.Set;
import java.util.HashSet;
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
    private static final Map<UUID, Boolean> WAS_FLYING = new HashMap<>();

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
                boolean wasDead = player.deathTime > 0;
                if (player.getAbilities().flying) WAS_FLYING.put(player.getUUID(), true);
                revive(player);
                com.anotherstar.lolipickaxe.combat.Execution.reviveFields(player);
                player.setInvisible(false);
                player.setInvulnerable(true);
                // 被外部清掉碰撞/进入 noPhysics 时恢复，避免穿墙和“实体消失”。
                player.noPhysics = false;
                player.setNoGravity(false);
                if (wasDead || player.deathTime > 0) {
                    player.deathTime = 0;
                    player.setPose(net.minecraft.world.entity.Pose.STANDING);
                    if (Boolean.TRUE.equals(WAS_FLYING.get(player.getUUID()))
                            && player.getAbilities().mayfly) {
                        player.getAbilities().flying = true;
                    }
                }
                if (wasRemoved && player.connection != null) {
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundAddPlayerPacket(player));
                }
                if ((player.tickCount % 20) == 0 && player.inventoryMenu != null) {
                    player.inventoryMenu.broadcastChanges();
                }
                var maxHealth = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (maxHealth != null) {
                    // 外部神器可能给最大生命加负修正或直接把基础值改成 0。
                    for (var modifier : java.util.List.copyOf(maxHealth.getModifiers())) {
                        maxHealth.removeModifier(modifier);
                    }
                    if (maxHealth.getBaseValue() < 20.0D) maxHealth.setBaseValue(20.0D);
                    if (maxHealth.getValue() < 20.0D) maxHealth.setBaseValue(20.0D);
                }
                LoliCombat.keepAlive(player);
                com.anotherstar.lolipickaxe.combat.Execution.setHealthRaw(player, player.getMaxHealth());
                if ((player.tickCount % 20) == 0 && player.connection != null && maxHealth != null) {
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket(
                            player.getId(), java.util.List.of(maxHealth)));
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetHealthPacket(
                            player.getMaxHealth(), player.getFoodData().getFoodLevel(),
                            player.getFoodData().getSaturationLevel()));
                }
                if (wasDead && player.connection != null) {
                    // 死亡动画/移除可能已发给其他玩家；补发一次生成包恢复可见性。
                    for (ServerPlayer viewer : level.players()) {
                        if (viewer.connection != null) {
                            viewer.connection.send(new net.minecraft.network.protocol.game.ClientboundAddPlayerPacket(player));
                        }
                    }
                }
            }
        }

        // 只保留当前仍受萝莉保护的玩家；失去萝莉后立即退出看门狗，避免影响普通玩家。
        WATCHED.entrySet().removeIf(entry -> entry.getValue().player()
                && !protectedPlayers.contains(entry.getKey()));
        WAS_FLYING.keySet().removeIf(id -> !protectedPlayers.contains(id));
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
        if (entity instanceof ServerPlayer player) {
            player.reviveCaps();
        }
    }
}
