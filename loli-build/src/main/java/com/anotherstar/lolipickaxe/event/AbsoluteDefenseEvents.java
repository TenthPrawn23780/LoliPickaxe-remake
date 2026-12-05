package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.combat.Protection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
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

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (ServerPlayer player : level.players()) {
                if (!Protection.isProtected(player)) continue;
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
