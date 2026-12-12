package com.anotherstar.lolipickaxe.recipe;

import com.anotherstar.lolipickaxe.item.AddonItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** 无序合成：二级生物灵魂 + 一级范围攻击 + 一级范围挖掘 → 储物室链接方块。 */
public class StorageLinkRecipe implements CraftingRecipe {

    private final CraftingBookCategory category;

    public StorageLinkRecipe(CraftingBookCategory category) {
        this.category = category;
    }

    @Override public CraftingBookCategory category() { return category; }

    /** 给配方书/JEI 提供可见的无序材料（实际档位仍由 matches 精确校验）。 */
    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.withSize(3, Ingredient.EMPTY);
        list.set(0, Ingredient.of(UpgradeType.ENTITY_SOUL.item()));
        list.set(1, Ingredient.of(UpgradeType.QUARTZ.item()));
        list.set(2, Ingredient.of(UpgradeType.EMERALD.item()));
        return list;
    }

    @Override
    public boolean matches(CraftingInput inv, Level level) {
        boolean soul = false, quartz = false, emerald = false;
        int count = 0;
        for (int i = 0; i < inv.size(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) continue;
            count++;
            if (stack.getItem() == UpgradeType.ENTITY_SOUL.item() && AddonItem.tier(stack) == 2) soul = true;
            else if (stack.getItem() == UpgradeType.QUARTZ.item() && AddonItem.tier(stack) == 1) quartz = true;
            else if (stack.getItem() == UpgradeType.EMERALD.item() && AddonItem.tier(stack) == 1) emerald = true;
            else return false;
        }
        return count == 3 && soul && quartz && emerald;
    }

    @Override
    public ItemStack assemble(CraftingInput inv, HolderLookup.Provider access) {
        return new ItemStack(com.anotherstar.lolipickaxe.api.LoliRegistryHolder.get().storageLink());
    }

    @Override public boolean canCraftInDimensions(int width, int height) { return width * height >= 3; }
    @Override public ItemStack getResultItem(HolderLookup.Provider access) { return new ItemStack(com.anotherstar.lolipickaxe.api.LoliRegistryHolder.get().storageLink()); }
    /** 1.21.2+ 新增抽象方法：本配方按 NBT 等级动态匹配，不进入配方书自动放置。 */
    @Override
    public net.minecraft.world.item.crafting.PlacementInfo placementInfo() {
        return net.minecraft.world.item.crafting.PlacementInfo.NOT_PLACEABLE;
    }

    @Override public RecipeSerializer<? extends CraftingRecipe> getSerializer() { return ModRecipes.STORAGE_LINK.get(); }
    @Override public NonNullList<ItemStack> getRemainingItems(CraftingInput inv) {
        return NonNullList.withSize(inv.size(), ItemStack.EMPTY);
    }
}
