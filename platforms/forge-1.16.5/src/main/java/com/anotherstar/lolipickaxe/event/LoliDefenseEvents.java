package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.play.server.SSpawnPlayerPacket;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.anotherstar.lolipickaxe.combat.LoliCombat;

/**
 * 绝对防御：萝莉实体、氪金萝莉、以及「勇气之霎」满级的普通萝莉。
 * 对处于绝对防御的目标，伤害在结算前被取消、血量每 tick 修正回最大值，因此服务端不产生死亡事实。
 * 普通萝莉只要装了勇气之霎但未满级，则按等级线性减伤（见 {@link #onHurt}）。
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class LoliDefenseEvents {

    private LoliDefenseEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onAttack(LivingAttackEvent event) {
        if (event.getEntityLiving().world.isRemote) return;
        if (!com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(event.getEntityLiving())) return;
        if (event.getEntityLiving() instanceof ServerPlayerEntity) {
            ServerPlayerEntity sp = (ServerPlayerEntity) event.getEntityLiving();
            AbsoluteDefenseEvents.markRestore(sp);
        }
        event.setCanceled(true);
        LoliCombat.keepAlive(event.getEntityLiving());
        resync(event.getEntityLiving());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onHurt(LivingHurtEvent event) {
        if (event.getEntityLiving().world.isRemote) return;
        LivingEntity entity = event.getEntityLiving();
        if (com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(entity)) {
            if (entity instanceof ServerPlayerEntity) {
                ServerPlayerEntity sp = (ServerPlayerEntity) entity;
                AbsoluteDefenseEvents.markRestore(sp);
            }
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

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onDamage(LivingDamageEvent event) {
        if (event.getEntityLiving().world.isRemote) return;
        if (!com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(event.getEntityLiving())) return;
        if (event.getEntityLiving() instanceof ServerPlayerEntity) {
            ServerPlayerEntity sp = (ServerPlayerEntity) event.getEntityLiving();
            AbsoluteDefenseEvents.markRestore(sp);
        }
        event.setCanceled(true);
        LoliCombat.keepAlive(event.getEntityLiving());
        resync(event.getEntityLiving());
    }

    /** 被攻击后客户端实体可能已被外部移除，补发一次实体生成包恢复渲染/碰撞。 */
    private static void resync(LivingEntity entity) {
        if (!(entity instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity player = (ServerPlayerEntity) entity;
        if (player.connection == null) return;
        // 只在服务端实体索引里真的找不到自己时补一次，避免重复生成包打乱客户端实体列表。
        if (player.world.getEntityByID(player.getEntityId()) != null) return;
        player.connection.sendPacket(new SSpawnPlayerPacket(player));
    }

    /** 兜底：即使其他模组绕过伤害事件直接把血打到 0，也撤销死亡事实。 */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntityLiving().world.isRemote) return;
        LivingEntity entity = event.getEntityLiving();
        if (!com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(entity)) return;
        event.setCanceled(true);
        LoliCombat.keepAlive(entity);
        if (entity instanceof PlayerEntity) {
            PlayerEntity player = (PlayerEntity) entity;
            boolean previousHealthWrite = com.anotherstar.lolipickaxe.combat.HealthGuard.beginHealthWrite();
            try { player.setHealth(player.getMaxHealth()); } finally {
                com.anotherstar.lolipickaxe.combat.HealthGuard.endHealthWrite(previousHealthWrite);
            }
            player.getFoodStats().setFoodLevel(20);
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (event.getPlayer().world.isRemote) return;
        if (!com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(event.getPlayer())) return;
        PlayerEntity player = event.getPlayer();
        boolean previousHealthWrite = com.anotherstar.lolipickaxe.combat.HealthGuard.beginHealthWrite();
            try { player.setHealth(player.getMaxHealth()); } finally {
                com.anotherstar.lolipickaxe.combat.HealthGuard.endHealthWrite(previousHealthWrite);
            }
    }
}
