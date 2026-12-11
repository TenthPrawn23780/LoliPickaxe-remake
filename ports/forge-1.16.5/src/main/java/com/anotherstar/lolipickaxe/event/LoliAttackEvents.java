package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.combat.DamageStore;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.combat.Protection;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.server.ServerLifecycleHooks;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 氪金萝莉攻击：命中即由服务端判定死亡，并向目标客户端发送对应的“恶搞”画面。
 * 目标如果是萝莉持有者，则交给绝对防御处理，不会死亡。
 *
 * <p>1.16.5 没有 1.20 的伤害类型标签与网络层：
 * 掉线打击用 LivingAttackEvent（在无敌帧/伤害取消之前触发）；
 * 客户端画面通过 {@link ClientEffectSink} 暴露注入点，网络层接入后即可真正下发。</p>
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class LoliAttackEvents {

    public static final int EFFECT_BLUE_SCREEN = 0;
    public static final int EFFECT_EXIT = 1;
    public static final int EFFECT_FAIL_RESPOND = 2;

    /** 客户端画面下发钩子；1.16.5 网络层尚未迁入，未注入时只记录日志。 */
    public interface ClientEffectSink {
        void send(ServerPlayerEntity player, int effect, int ticks);
    }

    private static volatile ClientEffectSink clientEffectSink;

    private LoliAttackEvents() {
    }

    public static void installClientEffectSink(ClientEffectSink sink) {
        clientEffectSink = sink;
    }

    /**
     * 掉线打击：手持氪金萝莉攻击玩家时，按配置踢出目标。
     * 使用 LivingAttackEvent（伤害结算与无敌帧判定之前触发），即使目标处于无敌/创造模式，
     * 或伤害被其他防护取消，也能保证踢出生效；不依赖 LivingHurtEvent 是否触发。
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onKickAttack(LivingAttackEvent event) {
        LivingEntity target = event.getEntityLiving();
        if (target == null || target.level.isClientSide) return;
        // forceKill 内部对非玩家目标会调用 hurt()，从而重入 LivingAttackEvent；
        // 此处跳过，保证踢人只由真实近战左键触发。
        if (LoliCombat.isForceKilling(target)) return;
        if (!(event.getSource().getEntity() instanceof PlayerEntity)) return;
        PlayerEntity attacker = (PlayerEntity) event.getSource().getEntity();
        if (event.getSource().getDirectEntity() != attacker) return;
        if (attacker == target) return;
        if (!(attacker.getMainHandItem().getItem() instanceof LoliPickaxeItem)) return;
        // 持有氪金萝莉的目标不会被踢出。
        if (target instanceof PlayerEntity && LoliCombat.isUltimateHolder((PlayerEntity) target)) return;
        tryKick(target);
    }

    /** 掉线打击的实际执行：延迟到当前 tick 结束再断开连接，避免在伤害事件中直接操作连接。 */
    public static void tryKick(LivingEntity target) {
        if (!EventSettings.getBoolean("kickPlayer", false)) return;
        if (!(target instanceof ServerPlayerEntity)) return;
        final ServerPlayerEntity player = (ServerPlayerEntity) target;
        if (player.connection == null) return;
        final ITextComponent reason = new StringTextComponent(
                EventSettings.getString("kickMessage", "被氪金萝莉踢出了服务器"));
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            player.connection.disconnect(reason);
            return;
        }
        server.execute(new Runnable() {
            @Override
            public void run() {
                if (player.connection != null) player.connection.disconnect(reason);
            }
        });
    }

    /**
     * 无视无敌帧：LivingAttackEvent 在 LivingEntity.hurt 的 invulnerableTime 判定之前触发，
     * 此时清零即可让每次挥击都按满额结算（仍受攻击速度限制，因为玩家攻击本身有冷却）。
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onLoliIgnoreIFrames(LivingAttackEvent event) {
        LivingEntity target = event.getEntityLiving();
        if (target == null || target.level.isClientSide) return;
        if (!(event.getSource().getEntity() instanceof PlayerEntity)) return;
        PlayerEntity attacker = (PlayerEntity) event.getSource().getEntity();
        if (event.getSource().getDirectEntity() != attacker) return;
        if (!(attacker.getMainHandItem().getItem() instanceof SmallLoliPickaxeItem)) return;
        target.invulnerableTime = 0;
    }

    /**
     * 普通萝莉近战数值兜底：阶乘集合会把攻击力推到极高，float 转换后可能变成
     * Infinity / NaN。NaN 会让原版血量相减得到 NaN，目标既不死亡也不掉血（假死）。
     * 这里在伤害结算前把非有限值钳成 Float.MAX_VALUE，保证必死且流程正常。
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onSmallLoliDamageGuard(LivingHurtEvent event) {
        LivingEntity target = event.getEntityLiving();
        if (target == null || target.level.isClientSide) return;
        if (LoliCombat.isForceKilling(target)) return;
        if (!(event.getSource().getEntity() instanceof PlayerEntity)) return;
        PlayerEntity attacker = (PlayerEntity) event.getSource().getEntity();
        if (event.getSource().getDirectEntity() != attacker) return;
        ItemStack weapon = attacker.getMainHandItem();
        if (!(weapon.getItem() instanceof SmallLoliPickaxeItem)) return;
        if (weapon.getItem() instanceof LoliPickaxeItem) return;
        if (!Float.isFinite(event.getAmount())) {
            event.setAmount(Float.MAX_VALUE);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity target = event.getEntityLiving();
        if (target == null || target.level.isClientSide) return;
        if (DamageStore.isSettling()) return;
        // forceKill / hitWithLoli 内部会主动 hurt，这里必须跳过，否则递归/取消会打断原版死亡流程。
        if (LoliCombat.isResolvingLoliHit()) return;
        if (LoliCombat.isForceKilling(target)) return;
        if (!(event.getSource().getEntity() instanceof PlayerEntity)) return;
        PlayerEntity attacker = (PlayerEntity) event.getSource().getEntity();
        if (event.getSource().getDirectEntity() != attacker) return;
        ItemStack weapon = attacker.getMainHandItem();
        if (!(weapon.getItem() instanceof LoliPickaxeItem)) return;
        if (!Factorial.canUse(weapon, attacker)) return;

        if (target == attacker || Protection.isProtectedExact(target)) return;

        event.setCanceled(true);

        if (target instanceof ServerPlayerEntity) {
            ServerPlayerEntity player = (ServerPlayerEntity) target;
            List<Integer> effects = new ArrayList<Integer>(3);
            if (EventSettings.getBoolean("blueScreenAttack", false)) effects.add(EFFECT_BLUE_SCREEN);
            if (EventSettings.getBoolean("exitAttack", false)) effects.add(EFFECT_EXIT);
            if (EventSettings.getBoolean("failRespondAttack", false)) effects.add(EFFECT_FAIL_RESPOND);
            if (!effects.isEmpty()) {
                int effect = effects.get(player.getRandom().nextInt(effects.size()));
                sendClientEffect(player, effect, effect == EFFECT_BLUE_SCREEN ? 160 : 120);
            }
        }

        LoliCombat.hitWithLoli(target, attacker, true);
    }

    /**
     * 普通萝莉装了「阶乘集合」后，近战命中额外追加真实伤害：
     * 完整攻击力写入目标 NBT 真伤储存，忽略护甲与附魔。
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onFactorialTrueDamage(LivingHurtEvent event) {
        LivingEntity target = event.getEntityLiving();
        if (target == null || target.level.isClientSide) return;
        if (DamageStore.isSettling()) return;
        if (LoliCombat.isResolvingLoliHit()) return;
        if (LoliCombat.isForceKilling(target)) return;
        if (!(event.getSource().getEntity() instanceof PlayerEntity)) return;
        PlayerEntity attacker = (PlayerEntity) event.getSource().getEntity();
        if (event.getSource().getDirectEntity() != attacker) return;
        ItemStack weapon = attacker.getMainHandItem();
        if (!(weapon.getItem() instanceof SmallLoliPickaxeItem)) return;
        if (weapon.getItem() instanceof LoliPickaxeItem) return;
        if (!Factorial.bonusesActive(weapon, attacker)) return;
        if (!Factorial.canUse(weapon, attacker)) return;
        BigDecimal extra = Factorial.trueDamageBig(weapon);
        if (extra.signum() <= 0) return;
        if (target == attacker || Protection.isProtectedExact(target)) return;
        DamageStore.submit(attacker, target, BigDecimal.ZERO, extra);
    }

    private static void sendClientEffect(ServerPlayerEntity player, int effect, int ticks) {
        ClientEffectSink sink = clientEffectSink;
        if (sink != null) {
            sink.send(player, effect, ticks);
            return;
        }
        // 网络层未接入时保持静默；攻击判定本身不受影响。
        LoliPickaxe.LOGGER.debug("[LoliPickaxe] 客户端特效请求未接入：player={}, effect={}, ticks={}",
                player.getName().getString(), Integer.valueOf(effect), Integer.valueOf(ticks));
    }
}
