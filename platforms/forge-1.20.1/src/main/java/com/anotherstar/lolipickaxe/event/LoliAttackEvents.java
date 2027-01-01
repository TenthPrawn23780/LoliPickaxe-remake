package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.combat.DamageStore;

/**
 * 氪金萝莉攻击：命中即由服务端判定死亡，并向目标客户端发送对应的“恶搞”画面。
 * 目标如果是萝莉持有者，则交给绝对防御处理，不会死亡。
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class LoliAttackEvents {

    public static final int EFFECT_BLUE_SCREEN = 0;
    public static final int EFFECT_EXIT = 1;
    public static final int EFFECT_FAIL_RESPOND = 2;

    private LoliAttackEvents() {}

    /**
     * 掉线打击：手持氪金萝莉攻击玩家时，按配置踢出目标。
     * 使用 LivingAttackEvent（伤害结算与无敌帧判定之前触发），即使目标处于无敌/创造模式，
     * 或伤害被其他防护取消，也能保证踢出生效；不依赖 LivingHurtEvent 是否触发。
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onKickAttack(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        // forceKill 内部对非玩家目标会调用 hurt()，从而重入 LivingAttackEvent；
        // 此处跳过，保证踢人只由真实近战左键触发，不被范围 / 朝面向 / 反击等 forceKill 路径带入。
        if (LoliCombat.isForceKilling(event.getEntity())) return;
        var src = event.getSource();
        if (!(src.getEntity() instanceof Player attacker) || src.getDirectEntity() != attacker) return;
        if (attacker == event.getEntity()) return;
        if (!(attacker.getMainHandItem().getItem() instanceof LoliPickaxeItem)) return;
        // 持有氪金萝莉的目标不会被踢出。
        if (event.getEntity() instanceof Player target && LoliCombat.isUltimateHolder(target)) return;
        tryKick(event.getEntity());
    }

    /** 掉线打击的实际执行：延迟到当前 tick 结束再断开连接，避免在伤害事件中直接操作连接。 */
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

    /**
     * 无视无敌帧：LivingAttackEvent 在 LivingEntity.hurt 的 invulnerableTime 判定之前触发，
     * 此时清零即可让每次挥击都按满额结算（仍受攻击速度限制，因为玩家攻击本身有冷却）。
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onLoliIgnoreIFrames(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        var src = event.getSource();
        if (!(src.getEntity() instanceof Player attacker) || src.getDirectEntity() != attacker) return;
        if (!(attacker.getMainHandItem().getItem()
                instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
        event.getEntity().invulnerableTime = 0;
    }

    /**
     * 普通萝莉近战数值兜底：阶乘集合会把攻击力推到极高，float 转换后可能变成
     * Infinity / NaN。NaN 会让原版血量相减得到 NaN，目标既不死亡也不掉血（假死）。
     * 这里在伤害结算前把非有限值钳成 Float.MAX_VALUE，保证必死且流程正常。
     */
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

    /** 氪金萝莉近战提前处理：在目标自定义 hurt/免疫判定之前直接执行，避免目标拒绝伤害后连事件都不触发。 */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void loli$unconditionalMelee(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (LoliCombat.isForceKilling(event.getEntity())) return;
        var src = event.getSource();
        if (!(src.getEntity() instanceof Player attacker) || src.getDirectEntity() != attacker) return;
        if (attacker == event.getEntity()) return;
        ItemStack weapon = attacker.getMainHandItem();
        if (!(weapon.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
        if (!com.anotherstar.lolipickaxe.core.Factorial.canUse(weapon, attacker)) return;
        LivingEntity target = event.getEntity();
        if (target == attacker || com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(target)) return;
        long actionId = com.anotherstar.lolipickaxe.combat.LoliActionRegistry.nextActionId();
        if (com.anotherstar.lolipickaxe.combat.LoliCombat.handleMeleeAttack(attacker, target, actionId)) {
            try { event.setCanceled(true); } catch (Throwable ignored) {}
        }
    }

    public static void onLoliAttackEarly(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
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
        // forceKill / hitWithLoli 内部会主动 hurt，这里必须跳过，否则递归/取消会打断原版死亡流程。
        if (LoliCombat.isResolvingLoliHit()) return;
        if (LoliCombat.isForceKilling(event.getEntity())) return;
        if (!(event.getSource().getEntity() instanceof Player attacker)) return;
        if (event.getSource().getDirectEntity() != attacker) return;
        ItemStack weapon = attacker.getMainHandItem();
        if (!(weapon.getItem() instanceof LoliPickaxeItem)) return;
        if (!com.anotherstar.lolipickaxe.core.Factorial.canUse(weapon, attacker)) return;

        LivingEntity target = event.getEntity();
        if (target == attacker || com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(target)) return;

        event.setCanceled(true);

        if (target instanceof ServerPlayer player) sendAllEffects(player);

        LoliCombat.hitWithLoli(target, attacker, true);
    }

    /**
     * 普通萝莉装了「阶乘集合」后，近战命中额外追加真实伤害：
     * 25% 的「上一档阶乘加成后的攻击力」，忽略护甲与附魔。
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onFactorialTrueDamage(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (DamageStore.isSettling()) return;
        if (LoliCombat.isResolvingLoliHit()) return;
        if (LoliCombat.isForceKilling(event.getEntity())) return;
        var src = event.getSource();
        // 真实伤害自身触发的 hurt 不再叠加，避免无限递归。
        if (src.is(com.anotherstar.lolipickaxe.registry.ModDamageTypes.LOLI_AREA)) return;
        if (!(src.getEntity() instanceof Player attacker)) return;
        if (src.getDirectEntity() != attacker) return;
        ItemStack weapon = attacker.getMainHandItem();
        if (!(weapon.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
        if (weapon.getItem() instanceof LoliPickaxeItem) return;
        if (!com.anotherstar.lolipickaxe.core.Factorial.bonusesActive(weapon, attacker)) return;
        if (!com.anotherstar.lolipickaxe.core.Factorial.canUse(weapon, attacker)) return;
        java.math.BigDecimal extra = com.anotherstar.lolipickaxe.core.Factorial.trueDamageBig(weapon);
        if (extra.signum() <= 0) return;
        LivingEntity target = event.getEntity();
        if (target == attacker || com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(target)) return;
        DamageStore.submit(attacker, target, java.math.BigDecimal.ZERO, extra);
    }
}
