package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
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
        if (event.getEntity().level().isClientSide()) return;
        if (!LoliCombat.isProtected(event.getEntity())) return;
        if (event.getEntity() instanceof ServerPlayer sp) AbsoluteDefenseEvents.markRestore(sp);
        event.setCanceled(true);
        LoliCombat.keepAlive(event.getEntity());
        resync(event.getEntity());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        LivingEntity entity = event.getEntity();
        if (LoliCombat.isProtected(entity)) {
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

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onDamage(LivingDamageEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (!LoliCombat.isProtected(event.getEntity())) return;
        if (event.getEntity() instanceof ServerPlayer sp) AbsoluteDefenseEvents.markRestore(sp);
        event.setCanceled(true);
        LoliCombat.keepAlive(event.getEntity());
        resync(event.getEntity());
    }

    /** 被攻击后客户端实体可能已被外部移除，补发一次实体生成包恢复渲染/碰撞。 */
    private static void resync(LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player) || player.connection == null) return;
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundAddPlayerPacket(player));
        // 被攻击后客户端可能把其他玩家实体一起丢掉，补发一次其他玩家的生成包。
        if (player.level() instanceof net.minecraft.server.level.ServerLevel level) {
            for (ServerPlayer other : level.players()) {
                if (other != player) {
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundAddPlayerPacket(other));
                }
            }
        }
    }

    /** 兜底：即使其他模组绕过伤害事件直接把血打到 0，也撤销死亡事实。 */
    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        LivingEntity entity = event.getEntity();
        if (!LoliCombat.isProtected(entity)) return;
        event.setCanceled(true);
        LoliCombat.keepAlive(entity);
        if (entity instanceof Player player) {
            player.reviveCaps();
            player.setHealth(player.getMaxHealth());
            player.getFoodData().setFoodLevel(20);
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (event.getEntity().level().isClientSide()) return;
        if (!LoliCombat.isProtected(event.getEntity())) return;
        Player player = event.getEntity();
        player.setHealth(player.getMaxHealth());
    }
}
