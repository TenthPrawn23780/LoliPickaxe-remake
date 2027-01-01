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
     * 热路径用：直接读 {@link VirtualEngine} 的每 tick 快照，O(1)。
     * 快照由 {@code AbsoluteDefenseEvents} 每 tick 用 {@link #isProtectedExact} 刷新。
     */
    public static boolean isProtected(LivingEntity entity) {
        if (entity instanceof LoliEntity) return true;
        if (!(entity instanceof Player player)) return false;
        if (player.getInventory() == null) return false;
        return VirtualEngine.serverProtected(player.getUUID());
    }

    /** 伤害/死亡等低频且必须准确的路径用：不走缓存。 */
    public static boolean isProtectedExact(LivingEntity entity) {
        if (entity instanceof LoliEntity) return true;
        if (!(entity instanceof Player player)) return false;
        if (player.getInventory() == null) return false;
        // 保护资格独立生命周期：已授予的资格不因一次读取失败而消失。
        if (LoliProtectionRegistry.has(player.getUUID())) return true;
        if (computeProtected(player)) {
            LoliProtectionRegistry.grant(player.getUUID(), player.level().getGameTime());
            LoliPlayerProtection.set(player.getUUID(), isUltimateHolder(player) ? 3.0F : 2.0F);
            return true;
        }
        return false;
    }

    /**
     * 明确的解除入口：撤销保护资格。
     * 保护只能被显式解除，不会因为「某一次检查没执行」而自动失效。
     */
    public static void revokeProtection(Player player) {
        if (player == null) return;
        LoliProtectionRegistry.revoke(player.getUUID());
        LoliPlayerProtection.forget(player.getUUID());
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
            // 拥有「氪金萝莉/普通萝莉储藏室」的玩家，即使里面是空的，也不会被实体萝莉攻击（源本语义）。
            if (com.anotherstar.lolipickaxe.storage.UltimateStorage.isUnlocked(player.getUUID())) return true;
            // 阶乘集合 3 级及以上持有者不会被实体萝莉攻击。
            for (ItemStack stack : HeldLoliEvents.findUsablePickaxes(player)) {
                if (Factorial.level(stack) >= 3) return true;
            }
            // 已收纳进专属储物室的萝莉同样视为持有，持有者不会被实体萝莉攻击。
            if (com.anotherstar.lolipickaxe.storage.UltimateStorage.hasAttackExemptLoli(player.getUUID())) return true;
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
        // 字段回溯：先恢复被外部改坏的关键字段（不含位置，避免影响正常移动）。
        try { LoliFieldBacktrack.restore(entity); } catch (Throwable ignored) {}
        // 必须读真实血量：虚拟读层会让 getHealth() 恒为满血，否则这里永远不会回血。
        float max = Math.max(1.0F, entity.getMaxHealth());
        float raw = Execution.readHealthRaw(entity);
        // 最小修复原则：只修异常的那一部分，正常部分不动。
        if (!Float.isFinite(raw) || raw < max) {
            Execution.setHealthRaw(entity, max);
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
        try { LoliFieldBacktrack.snapshot(entity); } catch (Throwable ignored) {}
        // 周期自愈：生命状态、负面效果、速度守卫
        try { LoliProtectionScrubber.enforceTick(entity); } catch (Throwable ignored) {}
        // 氪金萝莉神器级防御：持有者额外维持神器级保护
        try {
            if (entity instanceof Player && isUltimateHolder((Player) entity)) {
                LoliArtifact.onArtifactDefend(entity, 0L);
            }
        } catch (Throwable ignored) {}
    }
}
