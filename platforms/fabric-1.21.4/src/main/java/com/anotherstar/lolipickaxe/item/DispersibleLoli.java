package com.anotherstar.lolipickaxe.item;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 可被退散道具清除的实体标记。 */
public interface DispersibleLoli {

    boolean disperse(Level level, Player player, ItemStack stack);

    static boolean tryDisperse(Entity entity, Level level, Player player, ItemStack stack) {
        if (entity instanceof DispersibleLoli d) return d.disperse(level, player, stack);
        return false;
    }
}
