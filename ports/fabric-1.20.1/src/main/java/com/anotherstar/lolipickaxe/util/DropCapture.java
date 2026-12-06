package com.anotherstar.lolipickaxe.util;

import net.minecraft.world.entity.item.ItemEntity;

import java.util.List;

/** 死亡掉落捕获的共享状态（Entity 与 LivingEntity 两个 Mixin 之间传递）。 */
public final class DropCapture {

    public static final ThreadLocal<List<ItemEntity>> DROPS = new ThreadLocal<>();

    private DropCapture() {}
}
