package com.anotherstar.lolipickaxe.item;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/** 可被退散道具清除的实体标记。 */
public interface DispersibleLoli {

    boolean disperse(World level, PlayerEntity player, ItemStack stack);

    static boolean tryDisperse(Entity entity, World level, PlayerEntity player, ItemStack stack) {
        if (entity instanceof DispersibleLoli) { DispersibleLoli d = (DispersibleLoli) entity; return d.disperse(level, player, stack); }
        return false;
    }
}
