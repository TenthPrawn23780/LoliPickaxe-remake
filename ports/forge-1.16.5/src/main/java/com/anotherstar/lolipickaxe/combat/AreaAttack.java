package com.anotherstar.lolipickaxe.combat;

import com.anotherstar.lolipickaxe.core.Factorial;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;

import java.util.List;

/**
 * 范围攻击：潜行右键时把周围实体的判死交给绝对攻击层。
 *
 * <p>三条硬规则在这里统一兜住：
 * 1. 绝不攻击自己；
 * 2. 单次最多处理 {@link #MAX_TARGETS} 个目标，避免半径过大时卡顿（「不能卡」是底线）；
 * 3. 只提交给 {@link AbsoluteAttack#start}，由它统一执行「无视无敌、必杀」逻辑，
 *    受保护实体在那里被过滤，这里不重复判断。</p>
 */
public final class AreaAttack {

    /** 单次范围攻击的目标上限，防止半径过大造成卡顿。 */
    private static final int MAX_TARGETS = 256;

    /** 基础半径：没有阶乘时也有 4 格，保证普通萝莉的范围攻击可用。 */
    private static final double BASE_RADIUS = 4.0D;

    /** 阶乘加成后的半径上限，防止 1e1000 级别的数字直接把 AABB 撑爆。 */
    private static final double MAX_RADIUS = 64.0D;

    private AreaAttack() {}

    /** 服务端调用：对玩家周围实体发动一次范围判死。 */
    public static void perform(PlayerEntity player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) return;
        World world = player.level;
        if (world == null || world.isClientSide) return;

        double radius = radiusOf(stack);
        AxisAlignedBB box = player.getBoundingBox().expandTowards(radius, radius, radius);

        // 用 2 参重载，避免 1.16.5 里 Predicate 泛型签名差异；过滤放在循环里。
        List<LivingEntity> targets = world.getEntitiesOfClass(LivingEntity.class, box, new com.google.common.base.Predicate<LivingEntity>() {
            @Override public boolean apply(LivingEntity entity) { return entity != player && entity.isAlive(); }
        });

        int handled = 0;
        for (LivingEntity target : targets) {
            if (handled >= MAX_TARGETS) break;
            if (target == player || !target.isAlive()) continue;
            AbsoluteAttack.start(target, player);
            handled++;
        }
    }

    /** 半径 = 基础值 + 阶乘挖掘范围，封顶 64 格。 */
    public static double radiusOf(ItemStack stack) {
        double extra = 0.0D;
        try {
            extra = Factorial.digRange(stack);
        } catch (RuntimeException ignored) {
            // 数据异常时退回基础半径，绝不因为读取升级数据而抛错中断整个 tick。
            extra = 0.0D;
        }
        if (Double.isNaN(extra) || extra < 0.0D) extra = 0.0D;
        double radius = BASE_RADIUS + extra;
        return Math.min(MAX_RADIUS, radius);
    }
}
