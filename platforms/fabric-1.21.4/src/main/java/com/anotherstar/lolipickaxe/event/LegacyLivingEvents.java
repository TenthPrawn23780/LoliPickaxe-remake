package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.combat.DamageStore;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.core.LoliValues;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.anotherstar.lolipickaxe.bridge.LivingAttackEvent;
import com.anotherstar.lolipickaxe.bridge.LivingHurtEvent;
import com.anotherstar.lolipickaxe.bridge.SubscribeEvent;

import java.math.BigDecimal;

/**
 * 免伤、反打、常驻效果（主工程 event/HeldLoliEvents 的 Fabric 对应实现）。
 * 持有物统一走 {@link HeldLoliEvents} 的每 tick 缓存。
 */
public final class LegacyLivingEvents {

    private LegacyLivingEvents() {}

    public static ItemStack carriedPickaxe(Player player) { return HeldLoliEvents.carriedPickaxe(player); }

    public static ItemStack findPickaxe(Player player) { return HeldLoliEvents.findPickaxe(player); }

    public static java.util.List<ItemStack> findPickaxes(Player player) { return HeldLoliEvents.findPickaxes(player); }

    public static java.util.List<ItemStack> findUsablePickaxes(Player player) { return HeldLoliEvents.findUsablePickaxes(player); }

    public static java.util.List<ItemStack> menuPickaxes(Player player) { return HeldLoliEvents.menuPickaxes(player); }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (player.level().isClientSide()) return;
        ItemStack stack = HeldLoliEvents.findUsablePickaxe(player);
        if (stack.isEmpty()) return;
        if (event.getSource().is(net.minecraft.tags.DamageTypeTags.IS_FALL)
                && LoliGameplayEvents.hasFlightUpgrade(player)) {
            event.setCanceled(true);
            return;
        }
        double chance = LoliValues.dodge(LoliPickaxeLevels.get(stack, UpgradeType.COAL));
        if (LoliPickaxeLevels.get(stack, UpgradeType.COAL) > 0 && player.getRandom().nextDouble() < chance) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(receiveCanceled = true)
    public static void onAttack(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (player.level().isClientSide()) return;
        ItemStack stack = HeldLoliEvents.findUsablePickaxe(player);
        if (stack.isEmpty()) return;
        int level = LoliPickaxeLevels.get(stack, UpgradeType.OBSIDIAN);
        if (level <= 0) return;
        var src = event.getSource().getEntity();
        if (!(src instanceof LivingEntity attacker) || attacker == player) return;
        if (!(stack.getItem() instanceof LoliPickaxeItem)) {
            com.anotherstar.lolipickaxe.config.LegacyLoliSettings settings =
                    com.anotherstar.lolipickaxe.config.LegacyLoliSettings.read(stack);
            if (!settings.counterAttack) return;
            if (player.distanceTo(attacker) > Math.max(1, settings.attackRange)) return;
        } else {
            // 旧 Fabric 配置还没有 counterAttack 字段；get() 返回 "" 时按主工程默认 true 处理。
            String configured = com.anotherstar.lolipickaxe.config.LoliConfig.get("counterAttack");
            if (!configured.isEmpty() && !Boolean.parseBoolean(configured)) return;
            LoliCombat.hitWithLoli(attacker, player, true);
            return;
        }
        float dmg = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        // 反伤写入目标的 NBT 真伤储存，由 DamageStore 每 tick 结算。
        DamageStore.submit(player, attacker, BigDecimal.ZERO,
                BigDecimal.valueOf(Math.max(1.0D, dmg)));
        player.heal(Math.min(dmg * 0.5F, player.getMaxHealth() - player.getHealth()));
    }
}
