package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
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
        if (!LoliCombat.isProtected(event.getEntity())) return;
        event.setCanceled(true);
        LoliCombat.keepAlive(event.getEntity());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        LivingEntity entity = event.getEntity();
        if (LoliCombat.isProtected(entity)) {
            event.setCanceled(true);
            LoliCombat.keepAlive(entity);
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
        event.setCanceled(true);
        LoliCombat.keepAlive(event.getEntity());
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
            com.anotherstar.lolipickaxe.util.Compat.reviveCaps(player);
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
