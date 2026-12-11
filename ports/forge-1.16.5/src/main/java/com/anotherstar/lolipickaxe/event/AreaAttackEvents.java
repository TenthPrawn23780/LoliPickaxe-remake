package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.combat.DamageStore;
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.config.LegacyLoliSettings;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.core.LoliValues;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.monster.MonsterEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Predicate;

/**
 * 潜行右键 / 左键范围攻击。
 * 氪金萝莉使用配置项 killRange；普通萝莉使用自身配置，但不超过石英升级提供的上限。
 * 即使范围内没有目标也会播放动作、音效并提示（空挥也触发）。
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class AreaAttackEvents {

    private AreaAttackEvents() {
    }

    /** 潜行右键范围攻击。 */
    public static void areaAttack(PlayerEntity player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        if (!(stack.getItem() instanceof LoliPickaxeItem)
                && LoliPickaxeLevels.get(stack, UpgradeType.QUARTZ) <= 0
                && Factorial.level(stack) <= 0) {
            return;
        }
        areaAttack(player, stack, false);
    }

    /** 左键范围攻击：仅氪金萝莉，使用独立配置 leftKillRange。 */
    public static void leftAreaAttack(PlayerEntity player, ItemStack stack) {
        areaAttack(player, stack, true);
    }

    public static void areaAttack(PlayerEntity player, ItemStack stack, boolean leftClick) {
        if (player == null || stack == null || stack.isEmpty()) return;
        if (player.level.isClientSide) return;
        boolean loli = stack.getItem() instanceof LoliPickaxeItem;
        // 普通萝莉没有石英/阶乘时没有范围攻击，左键包也不能绕过。
        if (!loli && LoliPickaxeLevels.get(stack, UpgradeType.QUARTZ) <= 0
                && Factorial.level(stack) <= 0) {
            return;
        }
        // 氪金萝莉的强化范围攻击对全部生物生效（假人、动物、怪物），不再受配置限制。
        boolean allEntities = EventSettings.getBoolean("attackAllEntities", false) || loli;
        int radius;
        if (loli) {
            radius = Math.max(0, leftClick
                    ? EventSettings.getInt("leftKillRange", 64)
                    : EventSettings.getInt("killRange", 128));
        } else {
            LegacyLoliSettings settings = LegacyLoliSettings.read(stack);
            allEntities |= settings.attackAllEntities;
            // 左键用 leftAttackRange，蹲下右键用 attackRange，二者独立配置。
            int configured = leftClick ? settings.leftAttackRange : settings.attackRange;
            // 上限与 tooltip 的“范围攻击”数值一致；装了阶乘集合后取阶乘加成后的范围。
            boolean factorial = Factorial.bonusesActive(stack, player);
            int upgrade = factorial
                    ? Factorial.toInt(Factorial.hitRange(stack))
                    : LoliValues.hitRange(LoliPickaxeLevels.get(stack, UpgradeType.QUARTZ));
            radius = Math.max(1, Math.min(Math.max(0, configured), Math.max(1, upgrade)));
        }

        int count = hitArea(player, stack, radius, loli, allEntities);
        int side = Math.max(1, radius * 2 + 1);
        player.swing(Hand.MAIN_HAND, true);
        player.displayClientMessage(new TranslationTextComponent(
                "loliPickaxe.killrangeentity", Integer.valueOf(side), Integer.valueOf(count)), true);
        player.level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP,
                SoundCategory.PLAYERS, 1.0F, 1.0F);
    }

    private static int hitArea(PlayerEntity player, ItemStack stack, final int radius,
                               final boolean loli, final boolean allEntities) {
        if (!SmallLoliPickaxeItem.hasAnyUpgrade(stack)) return 0;
        final boolean allowed = Factorial.canUse(stack, player);
        final int cooldown = player.swingTime;
        final int count[] = new int[]{0};
        final double damage = Math.max(1.0D, player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        final boolean trueDamage = !loli && Factorial.bonusesActive(stack, player);
        // 真实伤害与目标无关，循环外算一次即可。
        final BigDecimal extraBig = trueDamage ? Factorial.trueDamageBig(stack) : BigDecimal.ZERO;
        Predicate<LivingEntity> predicate = new Predicate<LivingEntity>() {
            @Override
            public boolean test(LivingEntity entity) {
                if (entity == player) return false;
                return allEntities || entity instanceof MonsterEntity;
            }
        };
        List<LivingEntity> targets = player.level.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(radius + 0.7D, radius + 0.1D, radius + 0.7D),
                predicate);
        for (LivingEntity target : targets) {
            // 实体萝莉不受伤、不被击杀，但仍计入攻击数量提示。
            if (target instanceof LoliEntity) {
                count[0]++;
                continue;
            }
            if (loli && allowed) {
                // 氪金萝莉：范围攻击直接判定死亡（掉线打击仅近战左键触发，不在范围内触发）。
                LoliCombat.hitWithLoli(target, player, true);
            } else if (loli) {
                // 非制作者：只造成普通范围伤害，不触发萝莉真伤/处决。
                target.invulnerableTime = 0;
                target.hurt(DamageSource.playerAttack(player), damageToFloat(damage));
            } else {
                // 普通萝莉：每个目标都按满攻击力结算，不受连续攻击的蓄力衰减影响。
                target.invulnerableTime = 0;
                target.hurt(DamageSource.playerAttack(player), damageToFloat(damage));
                if (extraBig.signum() > 0) {
                    DamageStore.submit(player, target, BigDecimal.ZERO, extraBig);
                }
            }
            player.swingTime = cooldown;
            count[0]++;
        }
        player.resetAttackStrengthTicker();
        player.swingTime = cooldown;
        return count[0];
    }

    /** double 伤害转 float 时钳制：NaN / 溢出统一按 Float.MAX_VALUE 处理，避免假死。 */
    private static float damageToFloat(double value) {
        if (Double.isNaN(value)) return Float.MAX_VALUE;
        if (value <= 0.0D) return 0.0F;
        if (value >= Float.MAX_VALUE) return Float.MAX_VALUE;
        return (float) value;
    }
}
