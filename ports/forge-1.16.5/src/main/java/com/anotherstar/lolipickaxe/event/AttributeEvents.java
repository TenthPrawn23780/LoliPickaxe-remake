package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.core.LoliValues;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.ai.attributes.Attribute;
import net.minecraft.entity.ai.attributes.ModifiableAttributeInstance;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

import java.util.UUID;

/**
 * 攻击/攻速属性、fortune 同步与属性上限解锁；不带事件订阅，由 PassiveBonusEvents 调度。
 *
 * <p>1.16.5 的属性实例是 ModifiableAttributeInstance，修饰符用
 * AttributeModifier.Operation.ADDITION；附魔仍是 Enchantment 直接类型。</p>
 */
public final class AttributeEvents {

    private static final UUID ATK_UUID = UUID.fromString("3d1a1000-0000-4000-8000-000000000001");
    private static final UUID SPD_UUID = UUID.fromString("3d1a1000-0000-4000-8000-000000000002");

    private AttributeEvents() {
    }

    public static void applyAttributes(PlayerEntity player, ItemStack stack) {
        if (player == null) return;
        ModifiableAttributeInstance damage = player.getAttribute(Attributes.ATTACK_DAMAGE);
        ModifiableAttributeInstance speed = player.getAttribute(Attributes.ATTACK_SPEED);
        if (damage == null || speed == null) return;

        double attack = 0.0D;
        double attackSpeed = 0.0D;
        boolean active = stack != null && !stack.isEmpty() && Factorial.canUse(stack, player);
        if (active) {
            int gold = LoliPickaxeLevels.get(stack, UpgradeType.GOLD);
            int redstone = LoliPickaxeLevels.get(stack, UpgradeType.REDSTONE);
            boolean goldActive = gold > 0 || stack.getItem() instanceof LoliPickaxeItem;
            boolean redstoneActive = redstone > 0 || stack.getItem() instanceof LoliPickaxeItem;
            // 有阶乘时走阶乘叠算；没有阶乘时直接按单级升级数值，不能把 GOLD/REDSTONE 吞掉。
            if (goldActive) {
                attack = Factorial.level(stack) > 0
                        ? Factorial.attack(stack)
                        : LoliValues.attackDamage(gold);
            }
            if (redstoneActive) {
                attackSpeed = Factorial.level(stack) > 0
                        ? Factorial.attackSpeed(stack)
                        : LoliValues.attackSpeed(redstone);
            }
        }
        setModifier(damage, ATK_UUID, "LoliAttackDamage", attack);
        setModifier(speed, SPD_UUID, "LoliAttackSpeed", attackSpeed);
    }

    private static void setModifier(ModifiableAttributeInstance attribute, UUID id, String name, double amount) {
        AttributeModifier current = attribute.getModifier(id);
        if (amount == 0.0D) {
            if (current != null) attribute.removeModifier(id);
            return;
        }
        if (current != null && current.getAmount() == amount) return;
        if (current != null) attribute.removeModifier(id);
        attribute.addTransientModifier(new AttributeModifier(id, name, amount,
                AttributeModifier.Operation.ADDITION));
    }

    public static void syncFortune(PlayerEntity player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty() || player.inventory == null) return;
        int level = LoliPickaxeLevels.get(stack, UpgradeType.LAPIS);
        if (level <= 0) return;
        int target = LoliValues.fortune(level);
        ItemStack held = player.getMainHandItem();
        int current = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.BLOCK_FORTUNE, held);
        if (current == target) return;
        ItemStack copy = held.copy();
        copy.enchant(Enchantments.BLOCK_FORTUNE, target);
        copy.enchant(Enchantments.MOB_LOOTING, target);
        player.inventory.setItem(player.inventory.selected, copy);
    }

    /**
     * 原版攻击力 RangedAttribute 上限只有 2048，高级攻击升级会被截断。
     * 1.16.5 的字段名在运行时是 SRG 名，不能按 maxValue 反射；改为扫描 double 字段，
     * 只把正数上限（2048/1024）改成统一上限 1e307，minValue(0) 不动。
     */
    public static void unlockAttributeCaps() {
        unlock(Attributes.ATTACK_DAMAGE);
        unlock(Attributes.ATTACK_SPEED);
    }

    private static void unlock(Attribute attribute) {
        if (attribute == null) return;
        try {
            for (java.lang.reflect.Field field : attribute.getClass().getDeclaredFields()) {
                if (field.getType() != double.class) continue;
                field.setAccessible(true);
                double value = field.getDouble(attribute);
                if (value > 0.0D) {
                    field.setDouble(attribute, Factorial.MAX);
                    LoliPickaxe.LOGGER.info("[LoliPickaxe] 已解除属性上限：{}", attribute.getDescriptionId());
                }
            }
        } catch (Throwable throwable) {
            LoliPickaxe.LOGGER.warn("[LoliPickaxe] 解除属性上限失败", throwable);
        }
    }
}
