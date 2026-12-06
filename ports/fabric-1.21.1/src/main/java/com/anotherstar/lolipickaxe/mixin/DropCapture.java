package com.anotherstar.lolipickaxe.mixin;

import net.minecraft.world.entity.item.ItemEntity;

import java.util.List;

/** 死亡掉落捕获的共享状态（Entity 与 LivingEntity 两个 Mixin 之间传递）。 */
final class DropCapture {

    static final ThreadLocal<List<ItemEntity>> DROPS = new ThreadLocal<>();

    private DropCapture() {}
}
