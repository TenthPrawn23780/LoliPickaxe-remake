package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.core.LoliValues;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.UUID;

/** 攻击/攻速属性、fortune 同步与属性上限解锁；由 PassiveBonusEvents 调度。 */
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
        boolean active = !stack.isEmpty() && Factorial.canUse(stack, player);
        if (active) {
            int gold = LoliPickaxeLevels.get(stack, UpgradeType.GOLD);
            int redstone = LoliPickaxeLevels.get(stack, UpgradeType.REDSTONE);
            boolean goldActive = gold > 0 || stack.getItem() instanceof LoliPickaxeItem;
            boolean redActive = redstone > 0 || stack.getItem() instanceof LoliPickaxeItem;
            if (goldActive) {
                atk = Factorial.level(stack) > 0 ? Factorial.attack(stack) : LoliValues.attackDamage(gold);
            }
            if (redActive) {
                spdAmt = Factorial.level(stack) > 0 ? Factorial.attackSpeed(stack) : LoliValues.attackSpeed(redstone);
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
        attr.addPermanentModifier(new AttributeModifier(id, name, amount, AttributeModifier.Operation.ADD_VALUE));
    }

    public static void syncFortune(Player player, ItemStack stack) {
        int level = LoliPickaxeLevels.get(stack, UpgradeType.LAPIS);
        if (level <= 0) return;
        int target = LoliValues.fortune(level);
        ItemStack held = player.getMainHandItem();
        // 1.21.1：Enchantments.X 是 ResourceKey<Enchantment>，API 需要 Holder<Enchantment>。
        Holder<Enchantment> fortune = BuiltInRegistries.ENCHANTMENT.getHolder(Enchantments.FORTUNE).orElse(null);
        Holder<Enchantment> looting = BuiltInRegistries.ENCHANTMENT.getHolder(Enchantments.LOOTING).orElse(null);
        if (fortune == null || looting == null) return;
        int cur = EnchantmentHelper.getItemEnchantmentLevel(fortune, held);
        if (cur == target) return;
        ItemStack copy = held.copy();
        copy.enchant(fortune, target);
        copy.enchant(looting, target);
        player.getInventory().setItem(player.getInventory().selected, copy);
    }

    /** 反射解除攻击力/攻速上限，让假人等目标能显示真实伤害。 */
    public static void unlockAttributeCaps() {
        unlock(Attributes.ATTACK_DAMAGE);
        unlock(Attributes.ATTACK_SPEED);
    }

    private static void unlock(Holder<Attribute> attributeHolder) {
        // 1.21.1：Attributes.X 是 Holder<Attribute>，实际实例用 value() 取。
        Attribute attribute = attributeHolder.value();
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
