package com.anotherstar.lolipickaxe.util;

import net.minecraft.world.entity.item.ItemEntity;

import java.util.List;

/** 死亡掉落捕获的共享状态（Entity 与 LivingEntity 两个 Mixin 之间传递）。
 * 注意：必须放在 mixin 包之外——Mixin 会拒绝直接引用 mixin 包内未列入配置的类。 */
public final class DropCapture {

    public static final ThreadLocal<List<ItemEntity>> DROPS = new ThreadLocal<>();

    private DropCapture() {}
}
