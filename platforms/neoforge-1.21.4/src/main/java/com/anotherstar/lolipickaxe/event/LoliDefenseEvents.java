package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import com.anotherstar.lolipickaxe.combat.LoliCombat;

/**
 * 绝对防御：萝莉实体、氪金萝莉、以及「勇气之霎」满级的普通萝莉。
 * 与 1.20.1 主工程逐行一致，仅改了 MODID 常量来源；不复制任何防御逻辑。
 */
@EventBusSubscriber(modid = Constants.MODID)
public final class LoliDefenseEvents {

    private LoliDefenseEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onAttack(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        LivingEntity target = event.getEntity();
        // 功能压制：被压制的目标发出的伤害对受保护方无效（零交互制胜）。
        if (isSuppressedSource(event.getSource(), target)) {
            event.setCanceled(true);
            return;
        }
        if (!com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(target)) return;
        if (target instanceof ServerPlayer sp) AbsoluteDefenseEvents.markRestore(sp);
        event.setCanceled(true);
        LoliCombat.keepAlive(target);
        resync(target);
    }

    /**
     * 判断这次伤害是否来自被功能压制的目标。
     *
     * <p>只依据通用的「攻击来源」与压制记录，不识别任何模组身份。</p>
     */
    private static boolean isSuppressedSource(net.minecraft.world.damagesource.DamageSource source,
                                             LivingEntity target) {
        if (source == null || target == null) return false;
        if (!com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(target)) return false;
        if (!(source.getEntity() instanceof net.minecraft.world.entity.LivingEntity attacker)) return false;
        return com.anotherstar.lolipickaxe.combat.LoliRuntime.isSuppressed(
                attacker.getUUID(), target.level().getGameTime());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onHurt(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        LivingEntity entity = event.getEntity();
        if (com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(entity)) {
            if (entity instanceof ServerPlayer sp) AbsoluteDefenseEvents.markRestore(sp);
            event.setCanceled(true);
            LoliCombat.keepAlive(entity);
            resync(entity);
            return;
        }
        // 普通萝莉：按「勇气之霎」等级线性减伤，每级 10%；未装该升级时减伤为 0。
        double reduction = LoliCombat.injuryReduction(entity);
        if (reduction > 0.0) {
            event.setAmount(event.getAmount() * (float) (1.0 - reduction));
        }
    }

    /**
     * 兜底层：伤害已经通过 IncomingDamage 判定、即将真正扣血时再抹掉数值。
     * NeoForge 1.21 把 LivingDamageEvent 拆成 Pre/Post 且不可取消，
     * 所以这里用 Pre 把新伤害改成 0，语义等价于 Forge 版的 setCanceled(true)。
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onDamage(LivingDamageEvent.Pre event) {
        if (event.getEntity().level().isClientSide()) return;
        if (!com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(event.getEntity())) return;
        if (event.getEntity() instanceof ServerPlayer sp) AbsoluteDefenseEvents.markRestore(sp);
        event.setNewDamage(0.0F);
        LoliCombat.keepAlive(event.getEntity());
        resync(event.getEntity());
    }

    /** 被攻击后客户端实体可能已被外部移除，补发一次实体生成包恢复渲染/碰撞。 */
    private static void resync(LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player) || player.connection == null) return;
        // 只在服务端实体索引里真的找不到自己时补一次，避免重复生成包打乱客户端实体列表。
        if (player.level().getEntity(player.getId()) != null) return;
        // 1.21.1：ClientboundAddPlayerPacket 已移除，玩家统一用 ClientboundAddEntityPacket 生成。
        // 构造器需要 ServerEntity(ServerLevel, Entity, trackingRange, updateVelocity, packetConsumer)。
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
        if (!com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(entity)) return;
        event.setCanceled(true);
        LoliCombat.keepAlive(entity);
        if (entity instanceof Player player) {
            // 1.21.1：Player.reviveCaps() 已移除，改为 NeoForge 的 IEntityExtension.revive()。
            ((net.neoforged.neoforge.common.extensions.IEntityExtension) player).revive();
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
        if (!com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(event.getEntity())) return;
        Player player = event.getEntity();
        boolean previousHealthWrite = com.anotherstar.lolipickaxe.combat.HealthGuard.beginHealthWrite();
            try { player.setHealth(player.getMaxHealth()); } finally {
                com.anotherstar.lolipickaxe.combat.HealthGuard.endHealthWrite(previousHealthWrite);
            }
    }
}
