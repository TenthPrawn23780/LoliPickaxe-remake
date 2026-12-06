package com.anotherstar.lolipickaxe.ability;

import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.registry.ModDamageTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * 「阶乘集合」升级的数值与制作者逻辑。
 *
 * 单次变换：x -> x^2 / 2，x==1 时变成 2；每多一档再套一次。
 * 数值可能急速膨胀，统一钳制到 {@link #MAX}，并向下取整后再用于 int 语义，
 * 避免溢出成随机负数。
 */
public final class Factorial {

    public static final String TAG_CREATOR = "LoliCreator";
    /** 专属性开关：true = 只有制作者持有才生效；制作者可在配置里关闭。 */
    public static final String TAG_CREATOR_ONLY = "LoliCreatorOnly";

    /**
     * 统一上限，严格低于 1e308：原版暴击会再乘 1.5，若取到 1e308 会溢出成 Infinity，
     * 进而与血量相减产生 NaN（生物假死）。取 1e307 留出安全余量。
     */
    public static final double MAX = 1.0e307D;

    private Factorial() {}

    public static boolean isLoli(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof SmallLoliPickaxeItem;
    }

    /** 阶乘集合档位：0 未安装；氪金萝莉视为满级（终极）。 */
    public static int level(ItemStack stack) {
        if (!isLoli(stack)) return 0;
        if (stack.getItem() instanceof LoliPickaxeItem) return UpgradeType.FACTORIAL.maxLevel;
        int lv = LoliPickaxeLevels.get(stack, UpgradeType.FACTORIAL);
        return Math.max(0, Math.min(UpgradeType.FACTORIAL.maxLevel, lv));
    }

    public static double step(double value) {
        if (!Double.isFinite(value) || value <= 0) return 1.0;
        if (value == 1.0) return 2.0;
        double next = value * value / 2.0;
        if (!Double.isFinite(next) || next > MAX) return MAX;
        return next;
    }

    public static double apply(double base, int level) {
        double v = base <= 0 ? 1.0 : base;
        for (int i = 0; i < level; i++) v = step(v);
        return v;
    }

    /** int 语义：向下取整并钳制到 Integer.MAX_VALUE。 */
    public static int toInt(double value) {
        if (!Double.isFinite(value) || value <= 0) return 0;
        if (value >= Integer.MAX_VALUE) return Integer.MAX_VALUE;
        return (int) Math.floor(value);
    }

    /** 各升级的基准级数；氪金萝莉视为满级。 */
    private static int lvl(ItemStack stack, UpgradeType type) {
        if (stack.getItem() instanceof LoliPickaxeItem) return type.maxLevel;
        return LoliPickaxeLevels.get(stack, type);
    }

    public static double baseAttack(ItemStack s) { int g = lvl(s, UpgradeType.GOLD); return g > 0 ? LoliValues.attackDamage(g) : 1.0; }
    public static double baseAttackSpeed(ItemStack s) { int r = lvl(s, UpgradeType.REDSTONE); return r > 0 ? LoliValues.attackSpeed(r) : 4.0; }
    public static double baseHitRange(ItemStack s) { int q = lvl(s, UpgradeType.QUARTZ); return q > 0 ? LoliValues.hitRange(q) : 1.0; }
    public static double baseDigSpeed(ItemStack s) { int i = lvl(s, UpgradeType.IRON); return i > 0 ? LoliValues.diggingSpeed(i) : 4.0; }
    public static double baseDigLevel(ItemStack s) { int d = lvl(s, UpgradeType.DIAMOND); return d > 0 ? LoliValues.diggingLevel(d) : 1.0; }
    public static double baseDigRange(ItemStack s) { int e = lvl(s, UpgradeType.EMERALD); return e > 0 ? LoliValues.diggingRange(e) : 1.0; }
    public static double basePages(ItemStack s) { int n = lvl(s, UpgradeType.NETHER_STAR); return n > 0 ? LoliValues.backpackPage(n) : 2.0; }
    public static double baseStackLimit(ItemStack s) { return Math.max(1, LoliConfig.loliPickaxeSlotStackLimit); }

    public static double attack(ItemStack s) { return apply(baseAttack(s), level(s)); }
    public static double attackSpeed(ItemStack s) { return apply(baseAttackSpeed(s), level(s)); }
    public static double hitRange(ItemStack s) { return apply(baseHitRange(s), level(s)); }
    public static double digSpeed(ItemStack s) { return apply(baseDigSpeed(s), level(s)); }
    public static double digLevel(ItemStack s) { return apply(baseDigLevel(s), level(s)); }
    public static double digRange(ItemStack s) { return apply(baseDigRange(s), level(s)); }
    public static double pages(ItemStack s) { return apply(basePages(s), level(s)); }
    public static double stackLimit(ItemStack s) { return apply(baseStackLimit(s), level(s)); }

    /**
     * 真实伤害：取「当前档位加成后的完整攻击力」，无视护甲 / 附魔 / 抗性，
     * 与普通近战伤害叠加，因此总输出相当于翻倍（强化后远强于旧版的 25%）。
     */
    public static double trueDamage(ItemStack s) {
        int lv = level(s);
        if (lv <= 0) return 0;
        return apply(baseAttack(s), lv);
    }

    /** 忽略护甲等减伤的真实伤害来源（loli_area 在 bypasses_armor 标签内）。 */
    public static DamageSource trueDamageSource(Player player) {
        var holder = player.level().registryAccess()
                .registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                .getHolderOrThrow(ModDamageTypes.LOLI_AREA);
        return new DamageSource(holder, player, player);
    }

    /**
     * 真实伤害：直接改写目标血量，绕过护甲、附魔、抗性、无敌帧与各类「限伤」。
     * 超过剩余血量时也不走氪金萝莉的攻击判定，而是直接置零并走正常死亡流程；
     * 同时在短时间内锁定血量，防止目标用回血/重置血量的方式把血量设回去。
     */
    public static void applyTrueDamage(net.minecraft.world.entity.LivingEntity target, Player player, double amount) {
        if (target == null || player == null || amount <= 0.0D) return;
        if (target.level().isClientSide() || target.isRemoved()) return;
        if (com.anotherstar.lolipickaxe.event.LoliCombat.isProtected(target)) return;
        float current = target.getHealth();
        if (current <= 0.0F) return;

        // 破无敌帧：无敌时间、受击硬直与伤害吸收全部清零，保证真实伤害完整落地。
        target.invulnerableTime = 0;
        target.hurtTime = 0;
        target.setAbsorptionAmount(0.0F);
        target.setLastHurtByPlayer(player);
        target.setLastHurtByMob(player);

        DamageSource source = trueDamageSource(player);
        float next = (float) Math.max(0.0D, (double) current - amount);
        // 直接改写血量，不经过 hurt / forceKill，绕过一切护甲 / 限伤 / 无敌帧。
        target.setHealth(next);

        if (next <= 0.0F) {
            // 致死：走正常死亡结算（掉落、统计照常），而不是氪金萝莉的攻击路径。
            com.anotherstar.lolipickaxe.event.LoliCombat.dieByTrueDamage(target, source);
        } else {
            // 长时间锁死血量：防止目标通过回血 / 多段重置 / 限伤把血量改回去。
            com.anotherstar.lolipickaxe.event.LoliCombat.lockHealth(
                    target, next,
                    com.anotherstar.lolipickaxe.event.LoliCombat.KILL_LOCK_TICKS, source);
        }
    }

    /* ---------------- 制作者 ---------------- */

    public static UUID creator(ItemStack stack) {
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack);
        if (tag == null || !tag.hasUUID(TAG_CREATOR)) return null;
        try { return tag.getUUID(TAG_CREATOR); } catch (Exception e) { return null; }
    }

    /** 第一次获得带阶乘集合的物品的玩家即为制作者（氪金萝莉除外）。 */
    public static void claim(ItemStack stack, Player player) {
        if (!isLoli(stack) || player == null) return;
        if (stack.getItem() instanceof LoliPickaxeItem) return;
        if (level(stack) <= 0) return;
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack);
        if (tag != null && tag.hasUUID(TAG_CREATOR)) return;
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(stack);
        tag.putUUID(TAG_CREATOR, player.getUUID());
        com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(stack, tag);
    }

    public static boolean creatorOnly(ItemStack stack) {
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack);
        if (tag == null || !tag.contains(TAG_CREATOR_ONLY)) return true;
        return tag.getBoolean(TAG_CREATOR_ONLY);
    }

    public static void setCreatorOnly(ItemStack stack, boolean value) {
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(stack);
        tag.putBoolean(TAG_CREATOR_ONLY, value);
        com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(stack, tag);
    }

    /** 三级及以上默认只有制作者持有才生效；制作者可关闭专属性。 */
    public static boolean bonusesActive(ItemStack stack, Player player) {
        if (!isLoli(stack)) return false;
        int lv = level(stack);
        if (lv <= 0) return false;
        if (lv < 3) return true;
        if (stack.getItem() instanceof LoliPickaxeItem) return true;
        if (!creatorOnly(stack)) return true;
        UUID creator = creator(stack);
        if (creator == null) return true;
        return player != null && creator.equals(player.getUUID());
    }
}
