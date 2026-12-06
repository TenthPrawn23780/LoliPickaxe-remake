package com.anotherstar.lolipickaxe.item;

import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;

/** 挖掘等级 333：原版任何方块都低于它，配合 isCorrectToolForDrops 恒真即可挖基岩。 */
public final class LoliTier implements Tier {

    public static final LoliTier INSTANCE = new LoliTier();

    private LoliTier() {}

    @Override public int getUses() { return 0; }
    @Override public float getSpeed() { return 0.0F; }
    @Override public float getAttackDamageBonus() { return 0.0F; }
    @Override public int getEnchantmentValue() { return 0; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
    @Override public net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> getIncorrectBlocksForDrops() {
        return net.minecraft.tags.BlockTags.INCORRECT_FOR_STONE_TOOL;
    }
}
