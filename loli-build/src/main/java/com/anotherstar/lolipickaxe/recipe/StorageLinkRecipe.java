package com.anotherstar.lolipickaxe.recipe;

import com.anotherstar.lolipickaxe.item.AddonItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.registry.ModBlocks;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** 无序合成：二级生物灵魂 + 一级范围攻击 + 一级范围挖掘 → 储物室链接方块。 */
public class StorageLinkRecipe implements CraftingRecipe {

    private final ResourceLocation id;
    private final CraftingBookCategory category;

    public StorageLinkRecipe(ResourceLocation id, CraftingBookCategory category) {
        this.id = id;
        this.category = category;
    }

    @Override public ResourceLocation getId() { return id; }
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
    public boolean matches(CraftingContainer inv, Level level) {
        boolean soul = false, quartz = false, emerald = false;
        int count = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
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
    public ItemStack assemble(CraftingContainer inv, RegistryAccess access) {
        return new ItemStack(com.anotherstar.lolipickaxe.api.LoliRegistryHolder.get().storageLink());
    }

    @Override public boolean canCraftInDimensions(int width, int height) { return width * height >= 3; }
    @Override public ItemStack getResultItem(RegistryAccess access) { return new ItemStack(com.anotherstar.lolipickaxe.api.LoliRegistryHolder.get().storageLink()); }
    @Override public RecipeSerializer<?> getSerializer() { return ModRecipes.STORAGE_LINK.get(); }
    @Override public NonNullList<ItemStack> getRemainingItems(CraftingContainer inv) {
        return NonNullList.withSize(inv.getContainerSize(), ItemStack.EMPTY);
    }
}
