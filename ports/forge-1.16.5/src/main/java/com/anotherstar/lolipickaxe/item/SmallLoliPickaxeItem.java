package com.anotherstar.lolipickaxe.item;

/**
 * 普通萝莉镐的 1.16.5 最小 stub。
 *
 * <p>核心层只用它做 {@code instanceof} 判定，故保留 Item 继承关系即可；
 * 注册/模型/能力等完整实现留待后续接入。</p>
 */
public class SmallLoliPickaxeItem extends net.minecraft.item.PickaxeItem {

    public SmallLoliPickaxeItem(net.minecraft.item.Item.Properties props) {
        super(Tier.STUB, 0, 0.0F, props);
    }

    /** 与 1.16.5 Tier 接口一致的最小实现。 */
    private enum Tier implements net.minecraft.item.IItemTier {
        STUB;

        @Override public int getLevel() { return 0; }
        @Override public int getUses() { return 0; }
        @Override public float getSpeed() { return 0.0F; }
        @Override public float getAttackDamageBonus() { return 0.0F; }
        @Override public int getEnchantmentValue() { return 0; }
        @Override public net.minecraft.item.crafting.Ingredient getRepairIngredient() {
            return net.minecraft.item.crafting.Ingredient.EMPTY;
        }
    }
}
