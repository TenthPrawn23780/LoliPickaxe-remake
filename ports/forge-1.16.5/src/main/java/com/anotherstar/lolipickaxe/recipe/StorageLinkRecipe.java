package com.anotherstar.lolipickaxe.recipe;

import com.anotherstar.lolipickaxe.item.AddonItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.inventory.CraftingInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.ICraftingRecipe;
import net.minecraft.item.crafting.IRecipeSerializer;
import net.minecraft.item.crafting.IRecipeType;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.world.World;

/** 无序合成：二级生物灵魂 + 一级范围攻击 + 一级范围挖掘 → 储物室链接方块。 */
public class StorageLinkRecipe implements ICraftingRecipe {

    private final ResourceLocation id;

    public StorageLinkRecipe(ResourceLocation id) {
        this.id = id;
    }

    @Override public ResourceLocation getId() { return id; }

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
    public boolean matches(CraftingInventory inv, World level) {
        boolean soul = false, quartz = false, emerald = false;
        int count = 0;
        for (int i = 0; i < inv.getSizeInventory(); i++) {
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
    public ItemStack getCraftingResult(CraftingInventory inv) {
        return new ItemStack(com.anotherstar.lolipickaxe.api.LoliRegistryHolder.get().storageLink());
    }

    @Override public boolean canFit(int width, int height) { return width * height >= 3; }
    @Override public ItemStack getRecipeOutput() { return new ItemStack(com.anotherstar.lolipickaxe.api.LoliRegistryHolder.get().storageLink()); }
    @Override public IRecipeSerializer<?> getSerializer() { return ModRecipes.STORAGE_LINK.get(); }
    @Override public IRecipeType<?> getType() { return IRecipeType.CRAFTING; }
    @Override public boolean isDynamic() { return true; }
    @Override public NonNullList<ItemStack> getRemainingItems(CraftingInventory inv) {
        return NonNullList.withSize(inv.getSizeInventory(), ItemStack.EMPTY);
    }
}
