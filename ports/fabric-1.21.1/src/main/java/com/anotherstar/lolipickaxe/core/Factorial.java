package com.anotherstar.lolipickaxe.core;

import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.registry.ModDamageTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.UUID;
import com.anotherstar.lolipickaxe.combat.LoliCombat;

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

    /** 阶乘数值的绝对上限：1e1000。 */
    public static final BigDecimal MAX_BIG = BigDecimal.TEN.pow(1000);

    private static final BigDecimal TWO = BigDecimal.valueOf(2);
    private static final BigDecimal ONE = BigDecimal.ONE;
    private static final MathContext CONTEXT = MathContext.DECIMAL128;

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

    /** BigDecimal 版单步变换，上限 1e1000。 */
    public static BigDecimal stepBig(BigDecimal value) {
        if (value == null || value.signum() <= 0) return ONE;
        if (value.compareTo(ONE) == 0) return TWO;
        BigDecimal next = value.multiply(value, CONTEXT).divide(TWO, CONTEXT);
        return next.compareTo(MAX_BIG) > 0 ? MAX_BIG : next;
    }

    public static BigDecimal applyBig(BigDecimal base, int level) {
        BigDecimal value = base == null || base.signum() <= 0 ? ONE : base;
        for (int i = 0; i < level; i++) value = stepBig(value);
        return value;
    }

    /** double 无法表示 1e1000，这里只用于属性/范围等必须有 double 的场合。 */
    public static double toDouble(BigDecimal value) {
        if (value == null) return 0.0D;
        // double 属性值最高只给到 1e307，避免后续乘算溢出成 Infinity。
        if (value.compareTo(BigDecimal.valueOf(MAX)) >= 0) return MAX;
        return value.doubleValue();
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

    public static BigDecimal attackBig(ItemStack s) { return applyBig(BigDecimal.valueOf(baseAttack(s)), level(s)); }

    public static double attack(ItemStack s) { return toDouble(attackBig(s)); }
    public static double attackSpeed(ItemStack s) { return apply(baseAttackSpeed(s), level(s)); }
    public static double hitRange(ItemStack s) { return apply(baseHitRange(s), level(s)); }
    public static double digSpeed(ItemStack s) { return apply(baseDigSpeed(s), level(s)); }
    public static double digLevel(ItemStack s) { return apply(baseDigLevel(s), level(s)); }
    public static double digRange(ItemStack s) { return apply(baseDigRange(s), level(s)); }
    public static double pages(ItemStack s) { return apply(basePages(s), level(s)); }
    public static double stackLimit(ItemStack s) { return apply(baseStackLimit(s), level(s)); }

    /**
     * 单格堆叠上限的精确值（BigDecimal）：基数逐级 x -> x*x/2，不使用 double，也不钳制到 1e1000。
     * 因此阶乘增幅后可达 1e9999 以上，满足「堆叠上限不设限」的设计。
     */
    public static java.math.BigDecimal stackLimitBig(ItemStack s) {
        java.math.BigDecimal v = java.math.BigDecimal.valueOf(Math.max(1L, LoliConfig.loliPickaxeSlotStackLimit));
        int lv = level(s);
        for (int i = 0; i < lv; i++) {
            if (v.compareTo(java.math.BigDecimal.ONE) == 0) {
                v = java.math.BigDecimal.valueOf(2L);
            } else {
                v = v.multiply(v).divide(java.math.BigDecimal.valueOf(2L));
            }
        }
        return v;
    }

    /** 储物页数上限的精确值（BigDecimal），同样不钳制；调用方再按协议 int 上限处理。 */
    public static java.math.BigDecimal pagesBig(ItemStack s) {
        java.math.BigDecimal base = java.math.BigDecimal.valueOf(Math.max(2.0D, basePages(s)));
        java.math.BigDecimal v = base;
        int lv = level(s);
        for (int i = 0; i < lv; i++) {
            if (v.compareTo(java.math.BigDecimal.ONE) == 0) {
                v = java.math.BigDecimal.valueOf(2L);
            } else {
                v = v.multiply(v).divide(java.math.BigDecimal.valueOf(2L));
            }
        }
        return v;
    }

    /**
     * 真实伤害：取「当前档位加成后的完整攻击力」，无视护甲 / 附魔 / 抗性，
     * 与普通近战伤害叠加，因此总输出相当于翻倍（强化后远强于旧版的 25%）。
     */
    /**
     * 真实伤害 = （当前阶乘集合等级 - 1）时的加成普通伤害 × 1/4。
     *
     * <p>例：阶乘 2 级时，取 1 级对应的普通伤害再除以 4。
     * 1 级（等级-1 = 0）时普通伤害为基础值，同样除以 4。</p>
     */
    public static BigDecimal trueDamageBig(ItemStack s) {
        int lv = level(s);
        if (lv <= 0) return BigDecimal.ZERO;
        BigDecimal base = BigDecimal.valueOf(baseAttack(s));
        BigDecimal boosted = applyBig(base, lv - 1);
        BigDecimal value = boosted.divide(BigDecimal.valueOf(4L), CONTEXT);
        return value.compareTo(MAX_BIG) > 0 ? MAX_BIG : value;
    }

    public static double trueDamage(ItemStack s) {
        return toDouble(trueDamageBig(s));
    }

    /** 忽略护甲等减伤的真实伤害来源（loli_area 在 bypasses_armor 标签内）。 */
    public static DamageSource trueDamageSource(Player player) {
        var holder = player.level().registryAccess()
                .registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                .getHolderOrThrow(com.anotherstar.lolipickaxe.registry.ModDamageTypes.LOLI_AREA);
        return new DamageSource(holder, player, player);
    }

    /**
     * 真实伤害：直接改写目标血量，绕过护甲、附魔、抗性、无敌帧与各类「限伤」。
     * 超过剩余血量时也不走氪金萝莉的攻击判定，而是直接置零并走正常死亡流程；
     * 同时在短时间内锁定血量，防止目标用回血/重置血量的方式把血量设回去。
     */
    public static void applyTrueDamage(net.minecraft.world.entity.LivingEntity target, Player player, double amount) {
        if (!Double.isFinite(amount) || amount <= 0.0D) return;
        applyTrueDamage(target, player, BigDecimal.valueOf(amount));
    }

    /** 真伤入口：严格按 given 数值结算，超出部分交给溢出池。 */
    public static void applyTrueDamage(net.minecraft.world.entity.LivingEntity target, Player player, BigDecimal amount) {
        if (target == null || player == null || amount == null || amount.signum() <= 0) return;
        if (target.level().isClientSide() || target.isRemoved()) return;
        if (com.anotherstar.lolipickaxe.combat.LoliCombat.isProtected(target)) return;
        com.anotherstar.lolipickaxe.combat.DamageStore.submit(player, target, BigDecimal.ZERO, amount);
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
        tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(stack);
        tag.putUUID(TAG_CREATOR, player.getUUID());
        com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(stack, tag);
    }

    public static boolean creatorOnly(ItemStack stack) {
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack);
        if (tag == null || !tag.contains(TAG_CREATOR_ONLY)) return true;
        return tag.getBoolean(TAG_CREATOR_ONLY);
    }

    public static void setCreator(ItemStack stack, Player player) {
        if (stack == null || stack.isEmpty() || player == null) return;
        if (stack.getItem() instanceof LoliPickaxeItem) return;
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(stack);
        tag.putUUID(TAG_CREATOR, player.getUUID());
        com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(stack, tag);
    }

    /** 是否绑定了制作者且制作者不是该玩家：这种萝莉不允许放进自己的储物室。 */
    public static boolean belongsToOther(ItemStack stack, Player player) {
        if (stack == null || stack.isEmpty() || player == null) return false;
        if (!isLoli(stack)) return false;
        UUID creator = creator(stack);
        if (creator == null) return false;
        if (creator.getMostSignificantBits() == 0L && creator.getLeastSignificantBits() == 0L) return false;
        return !creator.equals(player.getUUID());
    }

    public static void setCreatorOnly(ItemStack stack, boolean value) {
        CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(stack);
        tag.putBoolean(TAG_CREATOR_ONLY, value);
        com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(stack, tag);
    }

    /** 四级起是否允许该玩家使用（配置关闭时任何人都能用）。 */
    public static boolean canUse(ItemStack stack, Player player) {
        if (!isLoli(stack) || player == null) return false;
        if (stack.getItem() instanceof LoliPickaxeItem) return true;
        if (level(stack) < 5) return true;
        if (!creatorOnly(stack)) return true;
        UUID creator = creator(stack);
        if (creator == null) return true;
        if (creator.getMostSignificantBits() == 0L && creator.getLeastSignificantBits() == 0L) return true;
        return creator.equals(player.getUUID());
    }

    /** 四级起只有制作者（或已配置允许他人使用）才获得加成。 */
    public static boolean bonusesActive(ItemStack stack, Player player) {
        if (!isLoli(stack)) return false;
        if (level(stack) <= 0) return false;
        if (level(stack) < 5) return true;
        return canUse(stack, player);
    }
}
