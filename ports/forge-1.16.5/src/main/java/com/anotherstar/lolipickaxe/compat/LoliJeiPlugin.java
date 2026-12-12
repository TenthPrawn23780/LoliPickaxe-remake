package com.anotherstar.lolipickaxe.compat;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.IRecipeLayout;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.ingredients.IIngredients;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.IRecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI 支持（1.16.5 / JEI 7.x）：
 * - 每种升级材料的「九合一个更高档」都会出现在 JEI 中；
 * - 每种材料的所有等级都作为催化剂，点击任意等级都能看到对应升级路线；
 * - 一级材料的原版合成配方由 data/lolipickaxe/recipes 下的普通有序配方提供，JEI 会自动显示。
 *
 * <p>1.16.5 的 JEI 是 7.x：分类实现 {@link IRecipeCategory}（1.20 的
 * {@code AbstractRecipeCategory} 与 {@code IRecipeLayoutBuilder} 都不存在），
 * 配方布局用 {@link IRecipeLayout#getItemStacks()}，子类型解释器只有
 * {@code apply(ItemStack)} 一个参数。</p>
 */
@JeiPlugin
public class LoliJeiPlugin implements IModPlugin {

    private static final ResourceLocation UID = new ResourceLocation(LoliPickaxe.MODID, "addon_superposition");

    public static final IRecipeType<AddonSuperposition> ADDON_SUPERPOSITION =
            IRecipeType.create(LoliPickaxe.MODID, "addon_superposition", AddonSuperposition.class);

    @Override
    public ResourceLocation getPluginUid() {
        return new ResourceLocation(LoliPickaxe.MODID, "jei_plugin");
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        // 先把两把萝莉的 NBT 差异全部视为子类型：无升级与任意升级组合在 JEI 中分别展示。
        registration.useNbtForSubtypes(
                com.anotherstar.lolipickaxe.registry.ModItems.SMALL_LOLI_PICKAXE.get(),
                com.anotherstar.lolipickaxe.registry.ModItems.LOLI_PICKAXE.get());
        for (UpgradeType type : UpgradeType.values()) {
            // 每种材料的每个等级在 JEI 中视为独立子类型（档位存在 Damage 里）。
            registration.registerSubtypeInterpreter(type.item(),
                    stack -> String.valueOf(stack.getDamage()));
        }
        // 萝莉本身按「已有升级组合」区分子类型，否则 JEI 会把无升级样本与满级样本合并成一条。
        registration.registerSubtypeInterpreter(
                com.anotherstar.lolipickaxe.registry.ModItems.SMALL_LOLI_PICKAXE.get(),
                LoliJeiPlugin::loliKey);
        registration.registerSubtypeInterpreter(
                com.anotherstar.lolipickaxe.registry.ModItems.LOLI_PICKAXE.get(),
                LoliJeiPlugin::loliKey);
    }

    private static String loliKey(ItemStack stack) {
        StringBuilder sb = new StringBuilder();
        for (UpgradeType type : UpgradeType.values()) {
            int level = com.anotherstar.lolipickaxe.core.LoliPickaxeLevels.get(stack, type);
            if (level > 0) sb.append(type.name()).append('=').append(level).append(';');
        }
        return sb.length() == 0 ? "base" : sb.toString();
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(
                new AddonSuperpositionCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        List<AddonSuperposition> recipes = new ArrayList<>();
        for (UpgradeType type : UpgradeType.values()) {
            for (int tier = 2; tier <= type.maxLevel; tier++) {
                recipes.add(new AddonSuperposition(type, tier));
            }
        }
        registration.addRecipes(recipes, ADDON_SUPERPOSITION);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (UpgradeType type : UpgradeType.values()) {
            for (int tier = 1; tier <= type.maxLevel; tier++) {
                registration.addRecipeCatalyst(type.stack(tier), ADDON_SUPERPOSITION);
            }
        }
    }

    /** 一条九合一配方：九个上一档材料 → 一个目标档材料。 */
    public static final class AddonSuperposition {
        private final UpgradeType type;
        private final int targetTier;

        public AddonSuperposition(UpgradeType type, int targetTier) {
            this.type = type;
            this.targetTier = targetTier;
        }

        public UpgradeType type() { return type; }

        public int targetTier() { return targetTier; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof AddonSuperposition)) return false;
            AddonSuperposition other = (AddonSuperposition) o;
            return java.util.Objects.equals(this.type, other.type)
                    && this.targetTier == other.targetTier;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hashCode(this.type) ^ this.targetTier;
        }

        @Override
        public String toString() {
            return "AddonSuperposition(type=" + this.type + ", targetTier=" + this.targetTier + ")";
        }
    }

    static final class AddonSuperpositionCategory implements IRecipeCategory<AddonSuperposition> {

        private final IDrawable background;
        private final IDrawable icon;

        AddonSuperpositionCategory(IGuiHelper helper) {
            this.background = helper.createBlankDrawable(116, 54);
            this.icon = helper.createDrawableIngredient(
                    UpgradeType.NETHER_STAR.stack(UpgradeType.NETHER_STAR.maxLevel));
        }

        @Override public ResourceLocation getUid() { return UID; }

        @Override public Class<? extends AddonSuperposition> getRecipeClass() { return AddonSuperposition.class; }

        @Override public ITextComponent getTitle() {
            return new TranslationTextComponent("jei.lolipickaxe.addon_superposition");
        }

        @Override public IDrawable getBackground() { return background; }

        @Override public IDrawable getIcon() { return icon; }

        @Override
        public void setRecipe(IRecipeLayout layout, AddonSuperposition recipe, IFocusGroup focuses) {
            ItemStack input = recipe.type().stack(recipe.targetTier() - 1);
            for (int i = 0; i < 9; i++) {
                int index = i;
                layout.getItemStacks().init(index, true, 1 + (i % 3) * 18, 1 + (i / 3) * 18);
                layout.getItemStacks().set(index, input);
            }
            layout.getItemStacks().init(9, false, 86, 19);
            layout.getItemStacks().set(9, recipe.type().stack(recipe.targetTier()));
        }

        @Override
        public void setIngredients(AddonSuperposition recipe, IIngredients ingredients) {
            List<ItemStack> inputs = new ArrayList<>();
            for (int i = 0; i < 9; i++) inputs.add(recipe.type().stack(recipe.targetTier() - 1));
            ingredients.setInputs(VanillaTypes.ITEM, inputs);
            ingredients.setOutput(VanillaTypes.ITEM, recipe.type().stack(recipe.targetTier()));
        }
    }
}
