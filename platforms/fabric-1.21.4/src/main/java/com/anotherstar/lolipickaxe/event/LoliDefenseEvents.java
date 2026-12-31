package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.combat.Protection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import com.anotherstar.lolipickaxe.bridge.LivingAttackEvent;
import com.anotherstar.lolipickaxe.bridge.LivingDamageEvent;
import com.anotherstar.lolipickaxe.bridge.LivingDeathEvent;
import com.anotherstar.lolipickaxe.bridge.LivingHurtEvent;
import com.anotherstar.lolipickaxe.bridge.PlayerEvent;
import com.anotherstar.lolipickaxe.bridge.EventPriority;
import com.anotherstar.lolipickaxe.bridge.SubscribeEvent;

/**
 * 绝对防御：萝莉实体、氪金萝莉、以及「勇气之霎」满级的普通萝莉。
 * 对处于绝对防御的目标，伤害在结算前被取消、血量每 tick 修正回最大值，因此服务端不产生死亡事实。
 * 普通萝莉只要装了勇气之霎但未满级，则按等级线性减伤（见 {@link #onHurt}）。
 */
public final class LoliDefenseEvents {

    private LoliDefenseEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onAttack(LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (!Protection.isProtectedExact(event.getEntity())) return;
        if (event.getEntity() instanceof ServerPlayer sp) AbsoluteDefenseEvents.markRestore(sp);
        event.setCanceled(true);
        LoliCombat.keepAlive(event.getEntity());
        resync(event.getEntity());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        LivingEntity entity = event.getEntity();
        if (Protection.isProtectedExact(entity)) {
            if (entity instanceof ServerPlayer sp) AbsoluteDefenseEvents.markRestore(sp);
            event.setCanceled(true);
            LoliCombat.keepAlive(entity);
            resync(entity);
            return;
        }
        double reduction = LoliCombat.injuryReduction(entity);
        if (reduction > 0.0) {
            event.setAmount(event.getAmount() * (float) (1.0 - reduction));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onDamage(LivingDamageEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (!Protection.isProtectedExact(event.getEntity())) return;
        if (event.getEntity() instanceof ServerPlayer sp) AbsoluteDefenseEvents.markRestore(sp);
        event.setCanceled(true);
        LoliCombat.keepAlive(event.getEntity());
        resync(event.getEntity());
    }

    /** 被攻击后客户端实体可能已被外部移除，补发一次实体生成包恢复渲染/碰撞。 */
    private static void resync(LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player) || player.connection == null) return;
        if (player.level().getEntity(player.getId()) != null) return;
        // 1.21.1：ClientboundAddPlayerPacket 已移除，玩家统一用 ClientboundAddEntityPacket 生成。
        if (!(player.level() instanceof net.minecraft.server.level.ServerLevel level)) return;
        net.minecraft.server.level.ServerEntity tracker = new net.minecraft.server.level.ServerEntity(
                level, player, 10, true, ignored -> { });
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundAddEntityPacket(player, tracker));
    }

    /** 兜底：即使其他模组绕过伤害事件直接把血打到 0，也撤销死亡事实。 */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        LivingEntity entity = event.getEntity();
        if (!Protection.isProtectedExact(entity)) return;
        event.setCanceled(true);
        LoliCombat.keepAlive(entity);
        if (entity instanceof Player player) {
            com.anotherstar.lolipickaxe.util.Compat.reviveCaps(player);
            boolean previousHealthWrite = com.anotherstar.lolipickaxe.combat.HealthGuard.beginHealthWrite();
            try { player.setHealth(player.getMaxHealth()); } finally {
                com.anotherstar.lolipickaxe.combat.HealthGuard.endHealthWrite(previousHealthWrite);
            }
            player.getFoodData().setFoodLevel(20);
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (event.getEntity().level().isClientSide()) return;
        if (!Protection.isProtectedExact(event.getEntity())) return;
        Player player = event.getEntity();
        boolean previousHealthWrite = com.anotherstar.lolipickaxe.combat.HealthGuard.beginHealthWrite();
            try { player.setHealth(player.getMaxHealth()); } finally {
                com.anotherstar.lolipickaxe.combat.HealthGuard.endHealthWrite(previousHealthWrite);
            }
    }
}
