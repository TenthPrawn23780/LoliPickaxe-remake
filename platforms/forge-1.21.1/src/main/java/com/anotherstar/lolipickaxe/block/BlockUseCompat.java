package com.anotherstar.lolipickaxe.block;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;

/** Forge 1.21.1 把 {@code Block.use} 拆成 useItemOn / useWithoutItem，这里统一做返回值转换。 */
public final class BlockUseCompat {

    private BlockUseCompat() {}

    /** 把旧 {@link InteractionResult} 转成手持物品交互结果。 */
    public static ItemInteractionResult toItemResult(InteractionResult result) {
        if (result == InteractionResult.CONSUME) return ItemInteractionResult.CONSUME;
        if (result == InteractionResult.SUCCESS) return ItemInteractionResult.SUCCESS;
        if (result == InteractionResult.FAIL) return ItemInteractionResult.FAIL;
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
}
