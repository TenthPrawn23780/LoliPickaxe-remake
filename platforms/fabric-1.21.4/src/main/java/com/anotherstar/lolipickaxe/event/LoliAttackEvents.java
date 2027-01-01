package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.combat.DamageStore;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.combat.Protection;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.anotherstar.lolipickaxe.bridge.LivingHurtEvent;
import com.anotherstar.lolipickaxe.bridge.EventPriority;
import com.anotherstar.lolipickaxe.bridge.SubscribeEvent;

import java.math.BigDecimal;

/**
 * 氪金萝莉攻击：命中即由服务端判定死亡，并向目标客户端发送对应的“恶搞”画面。
 * 目标如果是萝莉持有者，则交给绝对防御处理，不会死亡。
 */
public final class LoliAttackEvents {

    public static final int EFFECT_BLUE_SCREEN = 0;
    public static final int EFFECT_EXIT = 1;
    public static final int EFFECT_FAIL_RESPOND = 2;

    private LoliAttackEvents() {}

    /** 掉线打击：手持氪金萝莉攻击玩家时，按配置踢出目标。 */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onKickAttack(com.anotherstar.lolipickaxe.bridge.LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (LoliCombat.isForceKilling(event.getEntity())) return;
        var src = event.getSource();
        if (!(src.getEntity() instanceof Player attacker) || src.getDirectEntity() != attacker) return;
        if (attacker == event.getEntity()) return;
        if (!(attacker.getMainHandItem().getItem() instanceof LoliPickaxeItem)) return;
        if (event.getEntity() instanceof Player target && LoliCombat.isUltimateHolder(target)) return;
        tryKick(event.getEntity());
    }

    public static void tryKick(LivingEntity target) {
        if (!LoliConfig.kickPlayer) return;
        if (!(target instanceof ServerPlayer player)) return;
        if (player.hasDisconnected()) return;
        Component reason = Component.literal(LoliConfig.kickMessage);
        var server = player.getServer();
        if (server == null) {
            if (player.connection != null) player.connection.disconnect(reason);
            return;
        }
        server.execute(() -> {
            if (!player.hasDisconnected() && player.connection != null) {
                player.connection.disconnect(reason);
            }
        });
    }

    /** 无视无敌帧：在 LivingAttackEvent（invulnerableTime 判定之前）清零。 */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onLoliIgnoreIFrames(com.anotherstar.lolipickaxe.bridge.LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        var src = event.getSource();
        if (!(src.getEntity() instanceof Player attacker) || src.getDirectEntity() != attacker) return;
        if (!(attacker.getMainHandItem().getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
        event.getEntity().invulnerableTime = 0;
    }

    /** 普通萝莉近战数值兜底：非有限值钳成 Float.MAX_VALUE。 */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onSmallLoliDamageGuard(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (LoliCombat.isForceKilling(event.getEntity())) return;
        var src = event.getSource();
        if (!(src.getEntity() instanceof Player attacker) || src.getDirectEntity() != attacker) return;
        ItemStack weapon = attacker.getMainHandItem();
        if (!(weapon.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
        if (weapon.getItem() instanceof LoliPickaxeItem) return;
        if (!Float.isFinite(event.getAmount())) {
            event.setAmount(Float.MAX_VALUE);
        }
    }

    /** 氪金萝莉近战：取消事件、播放恶搞画面，再由 hitWithLoli 写入伤害账本。 */
    /** 氪金萝莉近战提前处理：在目标自定义 hurt/免疫判定之前直接执行，避免目标拒绝伤害后连事件都不触发。 */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    @SubscribeEvent(priority = com.anotherstar.lolipickaxe.bridge.EventPriority.HIGHEST, receiveCanceled = true)
    public static void loli$unconditionalMelee(com.anotherstar.lolipickaxe.bridge.LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (LoliCombat.isForceKilling(event.getEntity())) return;
        net.minecraft.world.damagesource.DamageSource src = event.getSource();
        if (!(src.getEntity() instanceof Player attacker) || src.getDirectEntity() != attacker) return;
        if (attacker == event.getEntity()) return;
        ItemStack weapon = attacker.getMainHandItem();
        if (!(weapon.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
        if (!com.anotherstar.lolipickaxe.core.Factorial.canUse(weapon, attacker)) return;
        LivingEntity target = event.getEntity();
        if (target == attacker || com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(target)) return;
        long actionId = com.anotherstar.lolipickaxe.combat.LoliActionRegistry.nextActionId();
        if (com.anotherstar.lolipickaxe.combat.LoliCombat.handleMeleeAttack(attacker, target, actionId)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = com.anotherstar.lolipickaxe.bridge.EventPriority.HIGHEST, receiveCanceled = true)
    public static void onLoliAttackEarly(com.anotherstar.lolipickaxe.bridge.LivingAttackEvent event) {
        handleEarly(event.getEntity(), event.getSource(), event);
    }

    private static void handleEarly(LivingEntity target, net.minecraft.world.damagesource.DamageSource src, Object event) {
        if (target == null || target.level().isClientSide()) return;
        if (DamageStore.isSettling() || LoliCombat.isResolvingLoliHit() || LoliCombat.isForceKilling(target)) return;
        if (!(src.getEntity() instanceof Player attacker) || src.getDirectEntity() != attacker) return;
        if (attacker == target) return;
        ItemStack weapon = attacker.getMainHandItem();
        if (!(weapon.getItem() instanceof LoliPickaxeItem)) return;
        if (!com.anotherstar.lolipickaxe.core.Factorial.canUse(weapon, attacker)) return;
        if (com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(target)) return;
        try { event.getClass().getMethod("setCanceled", boolean.class).invoke(event, true); } catch (Throwable ignored) {}
        if (target instanceof ServerPlayer player) sendAllEffects(player);
        LoliCombat.hitWithLoli(target, attacker, true);
    }

    /** 复刻原版：同时下发所有已开启的崩溃/蓝屏/无响应效果，而不是随机挑一个。 */
    private static void sendAllEffects(ServerPlayer player) {
        if (LoliConfig.blueScreenAttack) ModNetwork.sendClientEffect(player, EFFECT_BLUE_SCREEN, 160);
        if (LoliConfig.failRespondAttack) ModNetwork.sendClientEffect(player, EFFECT_FAIL_RESPOND, 120);
        if (LoliConfig.exitAttack) ModNetwork.sendClientEffect(player, EFFECT_EXIT, 120);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (DamageStore.isSettling()) return;
        if (LoliCombat.isResolvingLoliHit()) return;
        if (LoliCombat.isForceKilling(event.getEntity())) return;
        if (!(event.getSource().getEntity() instanceof Player attacker)) return;
        if (event.getSource().getDirectEntity() != attacker) return;
        ItemStack weapon = attacker.getMainHandItem();
        if (!(weapon.getItem() instanceof LoliPickaxeItem)) return;
        if (!Factorial.canUse(weapon, attacker)) return;

        LivingEntity target = event.getEntity();
        if (target == attacker || Protection.isProtectedExact(target)) return;

        event.setCanceled(true);

        if (target instanceof ServerPlayer player) sendAllEffects(player);

        LoliCombat.hitWithLoli(target, attacker, true);
    }

    /** 普通萝莉阶乘真伤：追加 25% 真伤，走 DamageStore.submit（不递归）。 */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onFactorialTrueDamage(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (DamageStore.isSettling()) return;
        if (LoliCombat.isResolvingLoliHit()) return;
        if (LoliCombat.isForceKilling(event.getEntity())) return;
        var src = event.getSource();
        if (src.is(com.anotherstar.lolipickaxe.registry.ModDamageTypes.LOLI_AREA)) return;
        if (!(src.getEntity() instanceof Player attacker)) return;
        if (src.getDirectEntity() != attacker) return;
        ItemStack weapon = attacker.getMainHandItem();
        if (!(weapon.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
        if (weapon.getItem() instanceof LoliPickaxeItem) return;
        if (!Factorial.bonusesActive(weapon, attacker)) return;
        if (!Factorial.canUse(weapon, attacker)) return;
        BigDecimal extra = Factorial.trueDamageBig(weapon);
        if (extra.signum() <= 0) return;
        LivingEntity target = event.getEntity();
        if (target == attacker || Protection.isProtectedExact(target)) return;
        DamageStore.submit(attacker, target, BigDecimal.ZERO, extra);
    }
}
