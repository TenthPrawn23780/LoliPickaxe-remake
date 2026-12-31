package com.anotherstar.lolipickaxe.item;

import net.minecraft.item.IItemTier;
import net.minecraft.item.crafting.Ingredient;

/** 挖掘等级 333：原版任何方块都低于它，配合 isCorrectToolForDrops 恒真即可挖基岩。 */
public final class LoliTier implements IItemTier {

    public static final LoliTier INSTANCE = new LoliTier();

    private LoliTier() {}

    @Override public int getMaxUses() { return 0; }
    @Override public float getEfficiency() { return 0.0F; }
    @Override public float getAttackDamage() { return 0.0F; }
    @Override public int getHarvestLevel() { return 333; }
    @Override public int getEnchantability() { return 0; }
    @Override public Ingredient getRepairMaterial() { return Ingredient.EMPTY; }
}
