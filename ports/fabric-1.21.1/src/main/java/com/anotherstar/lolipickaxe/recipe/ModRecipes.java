package com.anotherstar.lolipickaxe.recipe;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.item.AddonItem;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.registry.ModItems;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;
import com.anotherstar.lolipickaxe.registry.Reg;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 三个动态配方，语义与原版 1.12 源码一致：
 * - small_loli_pickaxe_up：普通萝莉 + 若干升级材料，每种材料至多一组，材料档位 = 当前级数 + 1。
 * - loli_pickaxe：全满普通萝莉 + 满档生物灵魂 → 氪金萝莉（带走 Pages / Blacklist）。
 * - loli_superposition：9 个同型同档材料 → 1 个高档；1 个高档材料 → 9 个低档。
 */
public class ModRecipes {

    public static final Reg<RecipeSerializer<SmallLoliUpgradeRecipe>> SMALL_UPGRADE =
            Reg.of(BuiltInRegistries.RECIPE_SERIALIZER, "small_loli_pickaxe_up",
                    new SimpleCraftingRecipeSerializer<>(SmallLoliUpgradeRecipe::new));
    public static final Reg<RecipeSerializer<LoliPickaxeUpgradeRecipe>> LOLI_UPGRADE =
            Reg.of(BuiltInRegistries.RECIPE_SERIALIZER, "loli_pickaxe",
                    new SimpleCraftingRecipeSerializer<>(LoliPickaxeUpgradeRecipe::new));
    public static final Reg<RecipeSerializer<SuperpositionRecipe>> SUPERPOSITION =
            Reg.of(BuiltInRegistries.RECIPE_SERIALIZER, "loli_superposition",
                    new SimpleCraftingRecipeSerializer<>(SuperpositionRecipe::new));

    /** 储物室链接方块配方序列化器。 */
    public static final Reg<RecipeSerializer<com.anotherstar.lolipickaxe.recipe.StorageLinkRecipe>> STORAGE_LINK =
            Reg.of(BuiltInRegistries.RECIPE_SERIALIZER, "storage_link",
                    new SimpleCraftingRecipeSerializer<>(
                            com.anotherstar.lolipickaxe.recipe.StorageLinkRecipe::new));

    public static void bootstrap() {}

    private ModRecipes() {}

    /** 普通萝莉逐级升级。 */
    public static class SmallLoliUpgradeRecipe implements CraftingRecipe {
        private final ResourceLocation id;
        private final CraftingBookCategory category;

        public SmallLoliUpgradeRecipe(ResourceLocation id, CraftingBookCategory category) {
            this.id = id;
            this.category = category;
        }

        @Override public CraftingBookCategory category() { return category; }

        @Override
        public boolean matches(CraftingContainer inv, Level level) {
            return scan(inv) != null;
        }

        @Override
        public ItemStack assemble(CraftingContainer inv, RegistryAccess access) {
            Map<UpgradeType, Integer> ups = scan(inv);
            if (ups == null) return ItemStack.EMPTY;
            ItemStack pick = findPickaxe(inv).copy();
            for (Map.Entry<UpgradeType, Integer> e : ups.entrySet()) {
                pick = LoliPickaxeLevels.set(pick, e.getKey(), LoliPickaxeLevels.get(pick, e.getKey()) + 1);
            }
            return pick;
        }

        /**
         * 返回本次要提升的材料类型（值恒为 1）。任何可疑情况都判为无效：
         * 多把镐、氪金萝莉、杂物、同型材料两组、材料堆叠数不为 1。
         */
        static Map<UpgradeType, Integer> scan(CraftingContainer inv) {
            ItemStack pick = ItemStack.EMPTY;
            Map<UpgradeType, Integer> ups = new LinkedHashMap<>();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (s.isEmpty()) continue;
                if (s.getItem().getClass() == SmallLoliPickaxeItem.class) {
                    if (!pick.isEmpty() || s.getCount() != 1) return null;
                    pick = s;
                } else if (s.getItem() instanceof AddonItem addon) {
                    if (s.getCount() != 1) return null;
                    if (ups.containsKey(addon.type())) return null;
                    ups.put(addon.type(), 1);
                } else {
                    return null;
                }
            }
            if (pick.isEmpty() || ups.isEmpty()) return null;
            for (UpgradeType t : ups.keySet()) {
                int tier = 0;
                boolean found = false;
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    ItemStack s = inv.getItem(i);
                    if (s.getItem() instanceof AddonItem a && a.type() == t) {
                        tier = AddonItem.tier(s);
                        found = true;
                    }
                }
                if (!found || tier > t.maxLevel) return null;
                if (tier - 1 != LoliPickaxeLevels.get(pick, t)) return null;
            }
            return ups;
        }

        static ItemStack findPickaxe(CraftingContainer inv) {
            for (int i = 0; i < inv.getContainerSize(); i++) {
                if (inv.getItem(i).getItem().getClass() == SmallLoliPickaxeItem.class) return inv.getItem(i);
            }
            return ItemStack.EMPTY;
        }

        @Override public boolean canCraftInDimensions(int w, int h) { return w >= 3 && h >= 3; }
        @Override public ItemStack getResultItem(RegistryAccess access) { return ItemStack.EMPTY; }
        @Override public NonNullList<Ingredient> getIngredients() { return NonNullList.create(); }
        @Override public boolean isSpecial() { return true; }
        @Override public ResourceLocation getId() { return id; }
        @Override public RecipeSerializer<?> getSerializer() { return ModRecipes.SMALL_UPGRADE.get(); }
    }

    /** 普通萝莉（13 项全满）+ 满档生物灵魂 → 氪金萝莉。 */
    public static class LoliPickaxeUpgradeRecipe implements CraftingRecipe {
        private final ResourceLocation id;
        private final CraftingBookCategory category;

        public LoliPickaxeUpgradeRecipe(ResourceLocation id, CraftingBookCategory category) {
            this.id = id;
            this.category = category;
        }

        @Override public CraftingBookCategory category() { return category; }

        @Override
        public boolean matches(CraftingContainer inv, Level level) {
            ItemStack pick = ItemStack.EMPTY;
            ItemStack soul = ItemStack.EMPTY;
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (s.isEmpty()) continue;
                if (s.getItem().getClass() == SmallLoliPickaxeItem.class) {
                    if (!pick.isEmpty() || s.getCount() != 1) return false;
                    pick = s;
                } else if (s.getItem() instanceof AddonItem a && a.type() == UpgradeType.ENTITY_SOUL) {
                    if (!soul.isEmpty() || s.getCount() != 1) return false;
                    soul = s;
                } else {
                    return false;
                }
            }
            if (pick.isEmpty() || soul.isEmpty()) return false;
            if (AddonItem.tier(soul) != UpgradeType.ENTITY_SOUL.maxLevel) return false;
            for (UpgradeType t : UpgradeType.values()) {
                if (t == UpgradeType.ENTITY_SOUL || t == UpgradeType.FACTORIAL) continue;
                if (LoliPickaxeLevels.get(pick, t) < t.maxLevel) return false;
            }
            return true;
        }

        @Override
        public ItemStack assemble(CraftingContainer inv, RegistryAccess access) {
            if (!matches(inv, null)) return ItemStack.EMPTY;
            ItemStack pick = SmallLoliUpgradeRecipe.findPickaxe(inv);
            ItemStack result = new ItemStack(ModItems.LOLI_PICKAXE.get());
            CompoundTag src = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(pick);
            if (src != null) {
                if (src.contains(LoliPickaxeLevels.TAG_PAGES)) {
                    CompoundTag resultTag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(result);
                    resultTag.put(LoliPickaxeLevels.TAG_PAGES, src.getCompound(LoliPickaxeLevels.TAG_PAGES).copy());
                    com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(result, resultTag);
                }
                if (src.contains(LoliPickaxeLevels.TAG_BLACKLIST)) {
                    CompoundTag resultTag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(result);
                    resultTag.put(LoliPickaxeLevels.TAG_BLACKLIST, src.getCompound(LoliPickaxeLevels.TAG_BLACKLIST).copy());
                    com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(result, resultTag);
                }
            }
            return result;
        }

        @Override public boolean canCraftInDimensions(int w, int h) { return w * h >= 2; }
        @Override public ItemStack getResultItem(RegistryAccess access) { return new ItemStack(ModItems.LOLI_PICKAXE.get()); }
        @Override public NonNullList<Ingredient> getIngredients() { return NonNullList.create(); }
        @Override public boolean isSpecial() { return true; }
        @Override public ResourceLocation getId() { return id; }
        @Override public RecipeSerializer<?> getSerializer() { return ModRecipes.LOLI_UPGRADE.get(); }
    }

    /** 叠合：9 合 1 升档；单放 1 个高档 → 9 个低档。 */
    public static class SuperpositionRecipe implements CraftingRecipe {
        private final ResourceLocation id;
        private final CraftingBookCategory category;

        public SuperpositionRecipe(ResourceLocation id, CraftingBookCategory category) {
            this.id = id;
            this.category = category;
        }

        @Override public CraftingBookCategory category() { return category; }

        @Override
        public boolean matches(CraftingContainer inv, Level level) {
            return scan(inv) != null;
        }

        /** 返回 {类型, 目标档位}；无效返回 null。 */
        private static int[] scan(CraftingContainer inv) {
            UpgradeType type = null;
            int tier = -1;
            int count = 0;
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (s.isEmpty()) continue;
                if (!(s.getItem() instanceof AddonItem a)) return null;
                if (s.getCount() != 1) return null;
                if (type == null) { type = a.type(); tier = AddonItem.tier(s); }
                else if (type != a.type() || tier != AddonItem.tier(s)) return null;
                count++;
            }
            if (type == null) return null;
            if (count == 9 && tier < type.maxLevel) return new int[]{type.ordinal(), tier + 1};
            if (count == 1 && tier > 1) return new int[]{type.ordinal(), -(tier - 1)};
            return null;
        }

        @Override
        public ItemStack assemble(CraftingContainer inv, RegistryAccess access) {
            int[] r = scan(inv);
            if (r == null) return ItemStack.EMPTY;
            UpgradeType type = UpgradeType.values()[r[0]];
            if (r[1] > 0) return type.stack(r[1]);
            ItemStack out = type.stack(-r[1]);
            out.setCount(9);
            return out;
        }

        @Override public boolean canCraftInDimensions(int w, int h) { return (w == 3 && h == 3) || (w == 1 && h == 1); }
        @Override public ItemStack getResultItem(RegistryAccess access) { return ItemStack.EMPTY; }
        @Override public NonNullList<Ingredient> getIngredients() { return NonNullList.create(); }
        @Override public boolean isSpecial() { return true; }
        @Override public ResourceLocation getId() { return id; }
        @Override public RecipeSerializer<?> getSerializer() { return ModRecipes.SUPERPOSITION.get(); }
    }

    /** 便于其它类判断物品是否为氪金萝莉。 */
    static boolean isLoli(ItemStack stack) { return stack.getItem() instanceof LoliPickaxeItem; }
}
