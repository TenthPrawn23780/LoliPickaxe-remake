package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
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
        if (event.getEntityLiving().world.isRemote) return;
        // forceKill 内部对非玩家目标会调用 hurt()，从而重入 LivingAttackEvent；
        // 此处跳过，保证踢人只由真实近战左键触发，不被范围 / 朝面向 / 反击等 forceKill 路径带入。
        if (LoliCombat.isForceKilling(event.getEntityLiving())) return;
        DamageSource src = event.getSource();
        if (!(src.getTrueSource() instanceof PlayerEntity)) return;
        PlayerEntity attacker = (PlayerEntity) src.getTrueSource();
        if (src.getImmediateSource() != attacker) return;
        if (attacker == event.getEntityLiving()) return;
        if (!(attacker.getHeldItemMainhand().getItem() instanceof LoliPickaxeItem)) return;
        // 持有氪金萝莉的目标不会被踢出。
        PlayerEntity target = event.getEntityLiving() instanceof PlayerEntity ? (PlayerEntity) event.getEntityLiving() : null;
        if (target != null && LoliCombat.isUltimateHolder(target)) return;
        tryKick(event.getEntityLiving());
    }

    /** 掉线打击的实际执行：延迟到当前 tick 结束再断开连接，避免在伤害事件中直接操作连接。 */
    public static void tryKick(LivingEntity target) {
        if (!LoliConfig.kickPlayer) return;
        if (!(target instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity player = (ServerPlayerEntity) target;
        if (player.hasDisconnected()) return;
        ITextComponent reason = new StringTextComponent(LoliConfig.kickMessage);
        MinecraftServer server = player.getServer();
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
     * 无视无敌帧：LivingAttackEvent 在 LivingEntity.hurt 的 hurtResistantTime 判定之前触发，
     * 此时清零即可让每次挥击都按满额结算（仍受攻击速度限制，因为玩家攻击本身有冷却）。
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onLoliIgnoreIFrames(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        if (event.getEntityLiving().world.isRemote) return;
        DamageSource src = event.getSource();
        if (!(src.getTrueSource() instanceof PlayerEntity)) return;
        PlayerEntity attacker = (PlayerEntity) src.getTrueSource();
        if (src.getImmediateSource() != attacker) return;
        if (!(attacker.getHeldItemMainhand().getItem()
                instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
        event.getEntityLiving().hurtResistantTime = 0;
    }

    /**
     * 普通萝莉近战数值兜底：阶乘集合会把攻击力推到极高，float 转换后可能变成
     * Infinity / NaN。NaN 会让原版血量相减得到 NaN，目标既不死亡也不掉血（假死）。
     * 这里在伤害结算前把非有限值钳成 Float.MAX_VALUE，保证必死且流程正常。
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onSmallLoliDamageGuard(LivingHurtEvent event) {
        if (event.getEntityLiving().world.isRemote) return;
        if (LoliCombat.isForceKilling(event.getEntityLiving())) return;
        DamageSource src = event.getSource();
        if (!(src.getTrueSource() instanceof PlayerEntity)) return;
        PlayerEntity attacker = (PlayerEntity) src.getTrueSource();
        if (src.getImmediateSource() != attacker) return;
        ItemStack weapon = attacker.getHeldItemMainhand();
        if (!(weapon.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
        if (weapon.getItem() instanceof LoliPickaxeItem) return;
        if (!Float.isFinite(event.getAmount())) {
            event.setAmount(Float.MAX_VALUE);
        }
    }

    /** 氪金萝莉近战提前处理：在目标自定义 hurt/免疫判定之前直接执行。 */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void loli$unconditionalMelee(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        if (event.getEntityLiving().world.isRemote) return;
        if (LoliCombat.isForceKilling(event.getEntityLiving())) return;
        net.minecraft.util.DamageSource src = event.getSource();
        if (!(src.getTrueSource() instanceof net.minecraft.entity.player.PlayerEntity)) return;
        if (src.getTrueSource() != src.getImmediateSource()) return;
        net.minecraft.entity.player.PlayerEntity attacker = (net.minecraft.entity.player.PlayerEntity) src.getTrueSource();
        if (attacker == event.getEntityLiving()) return;
        ItemStack weapon = attacker.getHeldItemMainhand();
        if (!(weapon.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
        if (!com.anotherstar.lolipickaxe.core.Factorial.canUse(weapon, attacker)) return;
        net.minecraft.entity.LivingEntity target = event.getEntityLiving();
        if (target == attacker || com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(target)) return;
        long actionId = com.anotherstar.lolipickaxe.combat.LoliActionRegistry.nextActionId();
        if (com.anotherstar.lolipickaxe.combat.LoliCombat.handleMeleeAttack(attacker, target, actionId)) {
            try { event.setCanceled(true); } catch (Throwable ignored) {}
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onLoliAttackEarly(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        LivingEntity target = event.getEntityLiving();
        if (target == null || target.world.isRemote) return;
        if (DamageStore.isSettling() || LoliCombat.isResolvingLoliHit() || LoliCombat.isForceKilling(target)) return;
        DamageSource src = event.getSource();
        if (!(src.getTrueSource() instanceof PlayerEntity)) return;
        PlayerEntity attacker = (PlayerEntity) src.getTrueSource();
        if (src.getImmediateSource() != attacker) return;
        if (attacker == target) return;
        ItemStack weapon = attacker.getHeldItemMainhand();
        if (!(weapon.getItem() instanceof LoliPickaxeItem)) return;
        if (!Factorial.canUse(weapon, attacker)) return;
        if (com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(target)) return;
        event.setCanceled(true);
        if (target instanceof ServerPlayerEntity) {
            ServerPlayerEntity player = (ServerPlayerEntity) target;
            sendAllEffects(player);
        }
        LoliCombat.hitWithLoli(target, attacker, true);
    }

    /** 复刻原版：同时下发所有已开启的崩溃/蓝屏/无响应效果，而不是随机挑一个。 */
    private static void sendAllEffects(ServerPlayerEntity player) {
        if (LoliConfig.blueScreenAttack) ModNetwork.sendClientEffect(player, EFFECT_BLUE_SCREEN, 160);
        if (LoliConfig.failRespondAttack) ModNetwork.sendClientEffect(player, EFFECT_FAIL_RESPOND, 120);
        if (LoliConfig.exitAttack) ModNetwork.sendClientEffect(player, EFFECT_EXIT, 120);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onHurt(LivingHurtEvent event) {
        if (event.getEntityLiving().world.isRemote) return;
        if (DamageStore.isSettling()) return;
        // forceKill / hitWithLoli 内部会主动 hurt，这里必须跳过，否则递归/取消会打断原版死亡流程。
        if (LoliCombat.isResolvingLoliHit()) return;
        if (LoliCombat.isForceKilling(event.getEntityLiving())) return;
        if (!(event.getSource().getTrueSource() instanceof PlayerEntity)) return;
        PlayerEntity attacker = (PlayerEntity) event.getSource().getTrueSource();
        if (event.getSource().getImmediateSource() != attacker) return;
        ItemStack weapon = attacker.getHeldItemMainhand();
        if (!(weapon.getItem() instanceof LoliPickaxeItem)) return;
        if (!com.anotherstar.lolipickaxe.core.Factorial.canUse(weapon, attacker)) return;

        LivingEntity target = event.getEntityLiving();
        if (target == attacker || com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(target)) return;

        event.setCanceled(true);

        if (target instanceof ServerPlayerEntity) {
            ServerPlayerEntity player = (ServerPlayerEntity) target;
            java.util.List<Integer> effects = new java.util.ArrayList<>(3);
            if (LoliConfig.blueScreenAttack) effects.add(EFFECT_BLUE_SCREEN);
            if (LoliConfig.exitAttack) effects.add(EFFECT_EXIT);
            if (LoliConfig.failRespondAttack) effects.add(EFFECT_FAIL_RESPOND);
            if (!effects.isEmpty()) {
                int effect = effects.get(player.world.rand.nextInt(effects.size()));
                ModNetwork.sendClientEffect(player, effect, effect == EFFECT_BLUE_SCREEN ? 160 : 120);
            }
        }

        LoliCombat.hitWithLoli(target, attacker, true);
    }

    /**
     * 普通萝莉装了「阶乘集合」后，近战命中额外追加真实伤害：
     * 25% 的「上一档阶乘加成后的攻击力」，忽略护甲与附魔。
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onFactorialTrueDamage(LivingHurtEvent event) {
        if (event.getEntityLiving().world.isRemote) return;
        if (DamageStore.isSettling()) return;
        if (LoliCombat.isResolvingLoliHit()) return;
        if (LoliCombat.isForceKilling(event.getEntityLiving())) return;
        DamageSource src = event.getSource();
        // 真实伤害自身触发的 hurt 不再叠加，避免无限递归。
        if (com.anotherstar.lolipickaxe.registry.ModDamageTypes.isLoliArea(src)) return;
        if (!(src.getTrueSource() instanceof PlayerEntity)) return;
        PlayerEntity attacker = (PlayerEntity) src.getTrueSource();
        if (src.getImmediateSource() != attacker) return;
        ItemStack weapon = attacker.getHeldItemMainhand();
        if (!(weapon.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
        if (weapon.getItem() instanceof LoliPickaxeItem) return;
        if (!com.anotherstar.lolipickaxe.core.Factorial.bonusesActive(weapon, attacker)) return;
        if (!com.anotherstar.lolipickaxe.core.Factorial.canUse(weapon, attacker)) return;
        java.math.BigDecimal extra = com.anotherstar.lolipickaxe.core.Factorial.trueDamageBig(weapon);
        if (extra.signum() <= 0) return;
        LivingEntity target = event.getEntityLiving();
        if (target == attacker || com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(target)) return;
        DamageStore.submit(attacker, target, java.math.BigDecimal.ZERO, extra);
    }
}
