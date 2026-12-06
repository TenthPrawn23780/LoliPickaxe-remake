package com.anotherstar.lolipickaxe.item;

import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ToolMaterial;

/**
 * 挖掘等级 333：原版任何方块都低于它，配合 isCorrectToolForDrops 恒真即可挖基岩。
 *
 * <p>1.21.2+ 把 {@code Tier} 改成了 record {@code ToolMaterial}，record 不能被实现，
 * 因此这里改为直接持有一个实例。</p>
 */
public final class LoliTier {

    public static final ToolMaterial INSTANCE = new ToolMaterial(
            BlockTags.INCORRECT_FOR_STONE_TOOL,
            0,
            0.0F,
            0.0F,
            0,
            ItemTags.STONE_TOOL_MATERIALS);

    private LoliTier() {}
}
