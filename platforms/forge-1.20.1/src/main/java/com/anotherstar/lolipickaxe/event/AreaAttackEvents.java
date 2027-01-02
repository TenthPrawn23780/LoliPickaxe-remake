package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.config.LegacyLoliSettings;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.core.LoliValues;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.combat.DamageStore;
import com.anotherstar.lolipickaxe.sound.ModSounds;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.InteractionHand;
import net.minecraft.sounds.SoundSource;

@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class AreaAttackEvents {

    private AreaAttackEvents() {}


    /**
     * 潜行右键范围攻击。
     * 氪金萝莉使用配置项 killRange；普通萝莉使用自身配置，但不超过石英升级提供的上限。
     * 即使范围内没有目标也会播放动作、音效并提示（空挥也触发）。
     */
    public static void areaAttack(Player player, ItemStack stack) {
        if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem)
                && LoliPickaxeLevels.get(stack, UpgradeType.QUARTZ) <= 0
                && com.anotherstar.lolipickaxe.core.Factorial.level(stack) <= 0) {
            return;
        }
        areaAttack(player, stack, false);
    }

    /** 左键范围攻击：仅氪金萝莉，使用独立配置 leftKillRange。 */
    public static void leftAreaAttack(Player player, ItemStack stack) {
        areaAttack(player, stack, true);
    }

    public static void areaAttack(Player player, ItemStack stack, boolean leftClick) {
        if (player.level().isClientSide()) return;
        boolean loli = stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
        // 普通萝莉没有石英/阶乘时没有范围攻击，左键包也不能绕过。
        if (!loli && LoliPickaxeLevels.get(stack, UpgradeType.QUARTZ) <= 0
                && com.anotherstar.lolipickaxe.core.Factorial.level(stack) <= 0) {
            return;
        }
        // 氪金萝莉的强化范围攻击对全部生物生效（假人、动物、怪物），不再受配置限制。
        boolean allEntities = LoliConfig.attackAllEntities || loli;
        int radius;
        if (loli) {
            radius = Math.max(0, leftClick ? LoliConfig.leftKillRange : LoliConfig.killRange);
        } else {
            com.anotherstar.lolipickaxe.config.LegacyLoliSettings settings =
                    com.anotherstar.lolipickaxe.config.LegacyLoliSettings.read(stack);
            allEntities |= settings.attackAllEntities;
            // 左键用 leftAttackRange，蹲下右键用 attackRange，二者独立配置。
            int configured = leftClick ? settings.leftAttackRange : settings.attackRange;
            // 上限与 tooltip 的“范围攻击”数值一致；装了阶乘集合后取阶乘加成后的范围。
            boolean fact = com.anotherstar.lolipickaxe.core.Factorial.bonusesActive(stack, player);
            int upgrade = fact
                    ? com.anotherstar.lolipickaxe.core.Factorial.toInt(
                            com.anotherstar.lolipickaxe.core.Factorial.hitRange(stack))
                    : LoliValues.hitRange(LoliPickaxeLevels.get(stack, UpgradeType.QUARTZ));
            radius = Math.max(1, Math.min(Math.max(0, configured), Math.max(1, upgrade)));
        }

        int count = hitArea(player, stack, radius, loli, allEntities);
        int side = Math.max(1, radius * 2 + 1);
        player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        player.displayClientMessage(Component.translatable("loliPickaxe.killrangeentity", side, count), true);
        player.level().playSound(null, player.blockPosition(), com.anotherstar.lolipickaxe.sound.ModSounds.LOLISUCCESS.get(),
                net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private static int hitArea(Player player, ItemStack stack, int radius, boolean loli, boolean allEntities) {
        if (!SmallLoliPickaxeItem.hasAnyUpgrade(stack)) return 0;
        boolean allowed = com.anotherstar.lolipickaxe.core.Factorial.canUse(stack, player);
        int cooldown = player.swingTime;
        int count = 0;
        double damage = Math.max(1.0D, player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        boolean trueDmg = !loli && com.anotherstar.lolipickaxe.core.Factorial.bonusesActive(stack, player);
        // 真实伤害与目标无关，循环外算一次即可。
        java.math.BigDecimal extraBig = trueDmg
                ? com.anotherstar.lolipickaxe.core.Factorial.trueDamageBig(stack)
                : java.math.BigDecimal.ZERO;
        final double fDamage = damage;
        final java.math.BigDecimal fExtra = extraBig;
        final boolean fLoli = loli;
        final boolean fAllowed = allowed;
        java.util.List<LivingEntity> targets = player.level().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(radius + 0.7D, radius + 0.1D, radius + 0.7D),
                e -> e != player
                        && (allEntities || e instanceof net.minecraft.world.entity.monster.Monster));
        if (targets.size() <= 32) {
            for (LivingEntity target : targets) {
                if (target instanceof com.anotherstar.lolipickaxe.entity.LoliEntity) {
                    count++;
                    continue;
                }
                applyAreaTarget(player, target, fLoli, fAllowed, fDamage, fExtra);
                player.swingTime = cooldown;
                count++;
            }
        } else {
            // 目标多时按分帧批量处理，避免单 tick 卡死。
            long gameTime = player.level().getGameTime();
            for (LivingEntity target : targets) {
                if (target instanceof com.anotherstar.lolipickaxe.entity.LoliEntity) {
                    count++;
                    continue;
                }
                com.anotherstar.lolipickaxe.combat.LoliAreaKillScheduler.submit(() -> {
                    if (player.isRemoved() || player.level().isClientSide()) return;
                    if (target.isRemoved() || !target.isAlive()) return;
                    applyAreaTarget(player, target, fLoli, fAllowed, fDamage, fExtra);
                }, gameTime);
                count++;
            }
        }
        player.resetAttackStrengthTicker();
        player.swingTime = cooldown;
        try {
            double nr = radius + 0.7D;
            count += com.anotherstar.lolipickaxe.combat.LoliNonEntity.killArea(player.level(),
                    player.getX() - nr, player.getY() - nr, player.getZ() - nr,
                    player.getX() + nr, player.getY() + nr, player.getZ() + nr);
        } catch (Throwable ignored) {
        }
        return count;
    }

    private static void applyAreaTarget(Player player, LivingEntity target, boolean loli, boolean allowed,
                                        double damage, java.math.BigDecimal extraBig) {
        if (loli && allowed) {
            // 氪金萝莉：范围攻击直接判定死亡（掉线打击仅近战左键触发，不在范围内触发）。
            LoliCombat.hitWithLoli(target, player, true);
        } else if (loli) {
            // 非制作者：只造成普通范围伤害，不触发萝莉真伤/处决。
            target.invulnerableTime = 0;
            target.hurt(player.damageSources().playerAttack(player), damageToFloat(damage));
        } else {
            // 普通萝莉：每个目标都按满攻击力结算，不受连续攻击的蓄力衰减影响。
            target.invulnerableTime = 0;
            target.hurt(player.damageSources().playerAttack(player), damageToFloat(damage));
            if (extraBig.signum() > 0) {
                com.anotherstar.lolipickaxe.combat.DamageStore.submit(player, target,
                        java.math.BigDecimal.ZERO, extraBig);
            }
        }
    }


    /** double 伤害转 float 时钳制：NaN / 溢出统一按 Float.MAX_VALUE 处理，避免假死。 */
    private static float damageToFloat(double value) {
        if (Double.isNaN(value)) return Float.MAX_VALUE;
        if (value <= 0.0D) return 0.0F;
        if (value >= Float.MAX_VALUE) return Float.MAX_VALUE;
        return (float) value;
    }
}
