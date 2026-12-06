package com.anotherstar.lolipickaxe.combat;

import com.anotherstar.lolipickaxe.core.LoliValues;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class Protection {

    /**
     * 同一 tick 内的保护判定缓存。
     *
     * <p>isProtected 会被 setHealth / getHealth / 各种事件反复调用，
     * 每次都要扫背包与饰品。这里按 tick 缓存结果，热路径只做一次 Map 查询。</p>
     */
    private static final java.util.Map<java.util.UUID, Cached> TICK_CACHE =
            new java.util.concurrent.ConcurrentHashMap<>();

    private record Cached(int tick, boolean value) {}

    /** 热路径用：同一 tick 内复用结果。 */
    public static boolean isProtected(LivingEntity entity) {
        if (entity instanceof LoliEntity) return true;
        if (!(entity instanceof Player player)) return false;
        if (player.getInventory() == null) return false;
        Cached cached = TICK_CACHE.get(player.getUUID());
        if (cached != null && cached.tick() == player.tickCount) return cached.value();
        boolean value = computeProtected(player);
        if (TICK_CACHE.size() > 64) TICK_CACHE.clear();
        TICK_CACHE.put(player.getUUID(), new Cached(player.tickCount, value));
        return value;
    }

    /** 伤害/死亡等低频且必须准确的路径用：不走缓存。 */
    public static boolean isProtectedExact(LivingEntity entity) {
        if (entity instanceof LoliEntity) return true;
        if (!(entity instanceof Player player)) return false;
        if (player.getInventory() == null) return false;
        return computeProtected(player);
    }

    /**
     * 绝对防御判定：
     * - 萝莉实体；
     * - 氪金萝莉持有者；
     * - 同一把普通萝莉同时满足：阶乘集合 ≥5、勇气之霎满级、回到过去满级。
     */
    private static boolean computeProtected(Player player) {
        // 氪金萝莉持有者从代码层完全免疫伤害与死亡。
        if (isUltimateHolder(player)) return true;
        for (ItemStack pick : HeldLoliEvents.findUsablePickaxes(player)) {
            // 必须是同一把普通萝莉同时满足三个条件；单独满级不给绝对防御。
            if (Factorial.level(pick) >= 5
                    && LoliPickaxeLevels.get(pick, UpgradeType.OBSIDIAN) >= UpgradeType.OBSIDIAN.maxLevel
                    && LoliPickaxeLevels.get(pick, UpgradeType.COAL) >= UpgradeType.COAL.maxLevel) {
                return true;
            }
        }
        return false;
    }

    /**
     * 实体萝莉的攻击豁免：萝莉实体本身，以及「氪金萝莉持有者 / 满级普通萝莉持有者」。
     * 无论武器在背包、副手还是已收纳进专属储物室，都视为持有。
     */
    public static boolean isLoliAttackExempt(LivingEntity entity) {
        if (entity instanceof LoliEntity) return true;
        if (entity instanceof Player player) {
            // 阶乘集合 3 级及以上持有者不会被实体萝莉攻击。
            for (ItemStack stack : HeldLoliEvents.findUsablePickaxes(player)) {
                if (Factorial.level(stack) >= 3) return true;
            }
            return false;
        }
        return false;
    }

    /**
     * 萝莉镐的减伤比例（0~1）：氪金萝莉恒为 1；
     * 普通萝莉按「勇气之霎」升级等级线性减伤，每级 +10%，满级 100%；未装该升级时为 0。
     */
    public static double injuryReduction(ItemStack pick) {
        if (pick == null || pick.isEmpty()) return 0.0;
        if (pick.getItem() instanceof LoliPickaxeItem) return 1.0;
        int level = LoliPickaxeLevels.get(pick, UpgradeType.OBSIDIAN);
        if (level <= 0) return 0.0;
        return Math.min(1.0, LoliValues.antiInjury(level));
    }

    /** 实体的减伤比例：萝莉实体恒为 1；玩家取背包中减伤最高的一把萝莉镐；其余为 0。 */
    public static double injuryReduction(LivingEntity entity) {
        if (entity instanceof LoliEntity) return 1.0;
        if (!(entity instanceof Player player)) return 0.0;
        double best = 0.0;
        for (ItemStack pick : HeldLoliEvents.findUsablePickaxes(player)) {
            best = Math.max(best, injuryReduction(pick));
        }
        return best;
    }

    /**
     * 持有氪金萝莉（LoliPickaxeItem）的玩家：免疫被踢出与被指令影响。
     * 只检查主手 / 副手 / 背包 / 光标 / 合成栏 / 饰品栏；收纳进专属储物室不算持有。
     */
    public static boolean isUltimateHolder(Player player) {
        if (player == null) return false;
        // Player 构造期 getInventory() 仍为 null，此时不能读手持/背包。
        if (player.getInventory() == null) return false;
        if (player.getMainHandItem().getItem() instanceof LoliPickaxeItem) return true;
        if (player.getOffhandItem().getItem() instanceof LoliPickaxeItem) return true;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).getItem() instanceof LoliPickaxeItem) return true;
        }
        // 整理背包时萝莉被举在光标上，或放在合成栏里，同样视为「持有」。
        if (player.containerMenu != null
                && player.containerMenu.getCarried().getItem() instanceof LoliPickaxeItem) return true;
        for (ItemStack stack : HeldLoliEvents.menuPickaxes(player)) {
            if (stack.getItem() instanceof LoliPickaxeItem) return true;
        }
        for (ItemStack stack : com.anotherstar.lolipickaxe.curios.CuriosCompat.stacks(player)) {
            if (stack.getItem() instanceof LoliPickaxeItem) return true;
        }
        return false;
    }

    /**
     * 把血量与生存状态修正回最大值：血量、受击硬直、着火、空气、伤害吸收、饱食度。
     * 不动 AI、背包与交互状态。
     */
    public static void keepAlive(LivingEntity entity) {
        if (entity.getHealth() < entity.getMaxHealth()) {
            Execution.setHealthRaw(entity, entity.getMaxHealth());
        }
        entity.hurtTime = 0;
        entity.deathTime = 0;
        entity.clearFire();
        if (entity.getRemainingFireTicks() > 0) entity.setRemainingFireTicks(0);
        if (entity.getAirSupply() < entity.getMaxAirSupply()) entity.setAirSupply(entity.getMaxAirSupply());
        if (entity.getAbsorptionAmount() > 0.0F) entity.setAbsorptionAmount(0.0F);
        if (entity instanceof Player player) {
            player.getFoodData().setFoodLevel(20);
            player.getFoodData().setSaturation(20.0F);
        }
        // 掉入虚空时拉回安全高度，配合伤害取消实现「虚空免疫」。
        if (entity.getY() < -60.0D) {
            entity.setPos(entity.getX(), -60.0D, entity.getZ());
            entity.setDeltaMovement(0.0D, 0.0D, 0.0D);
        }
    }
}
