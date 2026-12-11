package com.anotherstar.lolipickaxe.recipe;

import com.anotherstar.lolipickaxe.item.AddonItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/** 无序合成：二级生物灵魂 + 一级范围攻击 + 一级范围挖掘 → 储物室链接方块。 */
public class StorageLinkRecipe extends net.minecraft.world.item.crafting.CustomRecipe {

    private final CraftingBookCategory category;

    public StorageLinkRecipe(CraftingBookCategory category) {
        super(category);
        this.category = category;
    }

    @Override public CraftingBookCategory category() { return category; }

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

    @Override public RecipeType<?> getType() { return RecipeType.CRAFTING; }
    @Override public java.util.List<ItemStack> display() {
        return java.util.List.of(new ItemStack(com.anotherstar.lolipickaxe.api.LoliRegistryHolder.get().storageLink()));
    }

    @Override public RecipeSerializer<? extends net.minecraft.world.item.crafting.CustomRecipe> getSerializer() { return ModRecipes.STORAGE_LINK.get(); }
    @Override public NonNullList<ItemStack> getRemainingItems(CraftingInput inv) {
        return NonNullList.withSize(inv.size(), ItemStack.EMPTY);
    }
}
