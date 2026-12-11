package com.anotherstar.lolipickaxe.item;

import net.minecraft.item.IItemTier;
import net.minecraft.item.crafting.Ingredient;

/**
 * 萝莉镐的工具材质。
 *
 * <p>挖掘等级 333（远超原版下界合金的 4），挖掘速度取 Float.MAX_VALUE 走「瞬间挖掘」，
 * 与 1.20.1 主工程的 LoliTier 语义一致：不靠等级判断，靠
 * {@code isCorrectToolForDrops} 恒真 + 极高挖掘速度实现万物可挖。</p>
 */
public final class LoliTier implements IItemTier {

    public static final LoliTier INSTANCE = new LoliTier();

    /** 原版最高是 4（下界合金），这里给到 333 保证对所有方块都是「可挖掘」。 */
    private static final int LEVEL = 333;

    private LoliTier() {}

    @Override public int getLevel() { return LEVEL; }
    @Override public int getUses() { return 0; }
    @Override public float getSpeed() { return Float.MAX_VALUE; }
    @Override public float getAttackDamageBonus() { return 0.0F; }
    @Override public int getEnchantmentValue() { return 0; }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.EMPTY;
    }
}
