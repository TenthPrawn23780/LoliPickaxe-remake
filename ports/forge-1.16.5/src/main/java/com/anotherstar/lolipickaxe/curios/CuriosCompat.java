package com.anotherstar.lolipickaxe.curios;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

import java.util.Collections;
import java.util.List;

/**
 * Curios 饰品栏兼容的 1.16.5 最小 stub。
 *
 * <p>构建配置里尚未启用 Curios 依赖，因此这里不引用任何 Curios API 类型；
 * 核心层只用它枚举饰品栏物品，返回空列表即表示“无饰品”，判定绝不会抛异常。
 * 后续接入 Curios 时把 stacks() 改为真实查询即可，调用方无需改动。</p>
 */
public final class CuriosCompat {

    private CuriosCompat() {}

    /** 玩家饰品栏物品；未接入 Curios 时返回空列表。 */
    public static List<ItemStack> stacks(PlayerEntity player) {
        return Collections.emptyList();
    }
}
