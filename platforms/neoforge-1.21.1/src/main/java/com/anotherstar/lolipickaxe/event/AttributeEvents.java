package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.core.LoliValues;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

/** 攻击/攻速属性、fortune 同步与属性上限解锁；不带事件订阅，由 PassiveBonusEvents 调度。 */
public final class AttributeEvents {

    private AttributeEvents() {}

    // 1.21.1：AttributeModifier 的 id 从 UUID 改为 ResourceLocation。
    private static final net.minecraft.resources.ResourceLocation ATK_ID =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("lolipickaxe", "attack_damage");
    private static final net.minecraft.resources.ResourceLocation SPD_ID =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("lolipickaxe", "attack_speed");

    public static void applyAttributes(Player player, ItemStack stack) {
        // 1.21.1：Attributes.ATTACK_DAMAGE / ATTACK_SPEED 变成 Holder<Attribute>。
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
        setMod(dmg, ATK_ID, atk);
        setMod(spd, SPD_ID, spdAmt);
    }

    private static void setMod(AttributeInstance attr, net.minecraft.resources.ResourceLocation id, double amount) {
        AttributeModifier current = attr.getModifier(id);
        if (amount == 0.0D) {
            if (current != null) attr.removeModifier(id);
            return;
        }
        if (current != null && current.amount() == amount) return;
        if (current != null) attr.removeModifier(id);
        attr.addPermanentModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
    }

    public static void syncFortune(Player player, ItemStack stack) {
        // 注册表在部分上下文（如世界刚加载/客户端）可能不可用，异常时只跳过时运同步，
        // 绝不能让异常冒泡中断 onPlayerTick——否则主手持萝莉时 buff 续期会被整个跳过。
        try {

        int level = LoliPickaxeLevels.get(stack, UpgradeType.LAPIS);
        if (level <= 0) return;
        int target = LoliValues.fortune(level);
        ItemStack held = player.getMainHandItem();
        // 1.21.1：Enchantments.BLOCK_FORTUNE/MOB_LOOTING 是 ResourceKey<Enchantment>，
        // getItemEnchantmentLevel / ItemStack.enchant 需要 Holder<Enchantment>，用注册表转换。
        // 附魔是数据包提供的动态注册表，静态 RegistryAccess 里没有这一项（会抛 Missing registry），
        // 必须用玩家所在世界的 registryAccess()；取不到就安全跳过本次同步。
        var enchantments = player.level().registryAccess()
                .registry(net.minecraft.core.registries.Registries.ENCHANTMENT).orElse(null);
        if (enchantments == null) return;
        Holder<net.minecraft.world.item.enchantment.Enchantment> fortune =
                enchantments.getHolder(Enchantments.FORTUNE).orElse(null);
        Holder<net.minecraft.world.item.enchantment.Enchantment> looting =
                enchantments.getHolder(Enchantments.LOOTING).orElse(null);
        if (fortune == null || looting == null) return;
        int cur = EnchantmentHelper.getItemEnchantmentLevel(fortune, held);
        if (cur == target) return;
        ItemStack copy = held.copy();
        copy.enchant(fortune, target);
        copy.enchant(looting, target);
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

    private static void unlock(Holder<Attribute> attribute) {
        // 1.21.1：Attributes.X 是 Holder<Attribute>，实际实例用 value() 取。
        Attribute attr = attribute.value();
        try {
            for (java.lang.reflect.Field field : attr.getClass().getDeclaredFields()) {
                if (field.getType() != double.class) continue;
                field.setAccessible(true);
                double value = field.getDouble(attr);
                if (value > 0.0D) {
                    field.setDouble(attr, com.anotherstar.lolipickaxe.core.Factorial.MAX);
                    LoliPickaxe.LOGGER.info("[LoliPickaxe] 已解除属性上限：{}", attr.getDescriptionId());
                }
            }
        } catch (Throwable throwable) {
            LoliPickaxe.LOGGER.warn("[LoliPickaxe] 解除属性上限失败", throwable);
        }
    }
}
