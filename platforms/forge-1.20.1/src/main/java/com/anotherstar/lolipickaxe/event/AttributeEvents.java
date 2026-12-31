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
import com.anotherstar.lolipickaxe.combat.LoliCombat;
import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
import java.util.UUID;
import java.util.Map;
import java.util.Set;
import java.util.HashMap;
import java.util.List;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.Event;
import java.lang.reflect.Field;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** 攻击/攻速属性、fortune 同步与属性上限解锁；不带事件订阅，由 PassiveBonusEvents 调度。 */
public final class AttributeEvents {

    private AttributeEvents() {}

    private static final UUID ATK_UUID = UUID.fromString("3d1a1000-0000-4000-8000-000000000001");
    private static final UUID SPD_UUID = UUID.fromString("3d1a1000-0000-4000-8000-000000000002");


    public static void applyAttributes(Player player, ItemStack stack) {
        AttributeInstance dmg = player.getAttribute(Attributes.ATTACK_DAMAGE);
        AttributeInstance spd = player.getAttribute(Attributes.ATTACK_SPEED);
        if (dmg == null || spd == null) return;

        double atk = 0.0D;
        double spdAmt = 0.0D;
        boolean active = !stack.isEmpty() && com.anotherstar.lolipickaxe.core.Factorial.canUse(stack, player);
        if (active) {
            int gold = LoliPickaxeLevels.get(stack, UpgradeType.GOLD);
            int redstone = LoliPickaxeLevels.get(stack, UpgradeType.REDSTONE);
            boolean goldActive = gold > 0 || stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
            boolean redActive = redstone > 0 || stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
            // 有阶乘时走阶乘叠算；没有阶乘时直接按单级升级数值，不能把 GOLD/REDSTONE 吞掉。
            if (goldActive) {
                atk = com.anotherstar.lolipickaxe.core.Factorial.level(stack) > 0
                        ? com.anotherstar.lolipickaxe.core.Factorial.attack(stack)
                        : LoliValues.attackDamage(gold);
            }
            if (redActive) {
                spdAmt = com.anotherstar.lolipickaxe.core.Factorial.level(stack) > 0
                        ? com.anotherstar.lolipickaxe.core.Factorial.attackSpeed(stack)
                        : LoliValues.attackSpeed(redstone);
            }
        }
        setMod(dmg, ATK_UUID, "LoliAttackDamage", atk);
        setMod(spd, SPD_UUID, "LoliAttackSpeed", spdAmt);
    }

    private static void setMod(AttributeInstance attr, UUID id, String name, double amount) {
        AttributeModifier current = attr.getModifier(id);
        if (amount == 0.0D) {
            if (current != null) attr.removeModifier(id);
            return;
        }
        if (current != null && current.getAmount() == amount) return;
        if (current != null) attr.removeModifier(id);
        attr.addPermanentModifier(new AttributeModifier(id, name, amount, AttributeModifier.Operation.ADDITION));
    }

    public static void syncFortune(Player player, ItemStack stack) {
        // 注册表在部分上下文（如世界刚加载/客户端）可能不可用，异常时只跳过时运同步，
        // 绝不能让异常冒泡中断 onPlayerTick——否则主手持萝莉时 buff 续期会被整个跳过。
        try {

        int level = LoliPickaxeLevels.get(stack, UpgradeType.LAPIS);
        if (level <= 0) return;
        int target = LoliValues.fortune(level);
        ItemStack held = player.getMainHandItem();
        int cur = net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(
                net.minecraft.world.item.enchantment.Enchantments.BLOCK_FORTUNE, held);
        if (cur == target) return;
        ItemStack copy = held.copy();
        copy.enchant(net.minecraft.world.item.enchantment.Enchantments.BLOCK_FORTUNE, target);
        copy.enchant(net.minecraft.world.item.enchantment.Enchantments.MOB_LOOTING, target);
        player.getInventory().setItem(player.getInventory().selected, copy);
    
        } catch (Throwable ignored) {
        }
    }

    /* ---------------- 飞行 / 常驻效果 ---------------- */


    /**
     * 原版攻击力 RangedAttribute 上限只有 2048，高级攻击升级会被截断。
     * 反射解除攻击力/攻速上限，让假人等目标能显示真实伤害。
     */
    public static void unlockAttributeCaps() {
        // 生产环境字段是 SRG 名，不能按 maxValue 反射；改为扫描 double 字段，
        // 只把正数上限（2048/1024）改成统一上限 1e308，minValue(0) 不动。
        unlock(Attributes.ATTACK_DAMAGE);
        unlock(Attributes.ATTACK_SPEED);
    }

    private static void unlock(net.minecraft.world.entity.ai.attributes.Attribute attribute) {
        try {
            for (java.lang.reflect.Field field : attribute.getClass().getDeclaredFields()) {
                if (field.getType() != double.class) continue;
                field.setAccessible(true);
                double value = field.getDouble(attribute);
                if (value > 0.0D) {
                    field.setDouble(attribute, com.anotherstar.lolipickaxe.core.Factorial.MAX);
                    LoliPickaxe.LOGGER.info("[LoliPickaxe] 已解除属性上限：{}", attribute.getDescriptionId());
                }
            }
        } catch (Throwable throwable) {
            LoliPickaxe.LOGGER.warn("[LoliPickaxe] 解除属性上限失败", throwable);
        }
    }
}
