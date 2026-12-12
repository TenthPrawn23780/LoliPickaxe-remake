package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.item.LoliCards;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;

/**
 * 创造模式物品栏（1.16.5）。
 *
 * <p>1.16.5 没有创造模式标签注册表（{@code CREATIVE_MODE_TAB} 是 1.19.3+），
 * 物品栏就是 {@link ItemGroup} 的静态实例：重写 {@code createIcon()} 决定图标、
 * {@code fill(...)} 决定条目。索引取 {@code ItemGroup.GROUPS.length} 追加到原版末尾。</p>
 */
public final class ModCreativeTabs {

    public static final ItemGroup LOLI = new ItemGroup(ItemGroup.GROUPS.length, "itemGroup.loli") {
        @Override
        public ItemStack createIcon() {
            return new ItemStack(ModItems.LOLI_PICKAXE.get());
        }

        @Override
        public void fill(NonNullList<ItemStack> items) {
            // 无升级的普通萝莉放最前，确保 JEI 一定把它作为独立条目展示。
            items.add(new ItemStack(ModItems.SMALL_LOLI_PICKAXE.get()));
            items.add(SmallLoliPickaxeItem.maxedStack(ModItems.SMALL_LOLI_PICKAXE.get()));
            items.add(SmallLoliPickaxeItem.maxedStack(ModItems.LOLI_PICKAXE.get()));
            for (LoliCards.Card card : LoliCards.cards()) {
                ItemStack cardStack = new ItemStack(ModItems.LOLI_CARD.get());
                cardStack.getOrCreateTag().putString("picture", card.id());
                items.add(cardStack);
            }
            for (String group : LoliCards.groups()) {
                ItemStack album = new ItemStack(ModItems.LOLI_CARD_ALBUM.get());
                album.getOrCreateTag().putString("PictureGroup", group);
                items.add(album);
            }
            items.add(new ItemStack(ModItems.LOLI_CARD_ONLINE.get()));
            items.add(new ItemStack(ModItems.LOLI_RECORD.get()));
            items.add(new ItemStack(ModItems.LOLI_DISPERSAL.get()));
            items.add(new ItemStack(ModItems.BUG_ENTITY_CLEAR.get()));
            items.add(new ItemStack(ModItems.MAGIC_KEY.get()));
            items.add(new ItemStack(ModItems.LOLI_SPAWN_EGG.get()));
            items.add(new ItemStack(ModBlocks.LOLI_ALTAR.get()));
            items.add(new ItemStack(ModBlocks.PASSWORD_WORKBENCH.get()));
            items.add(new ItemStack(ModBlocks.LOLI_BLUE_SCREEN_TNT.get()));
            items.add(new ItemStack(ModBlocks.LOLI_EXIT_TNT.get()));
            items.add(new ItemStack(ModBlocks.LOLI_FAIL_RESPOND_TNT.get()));
            items.add(new ItemStack(ModBlocks.STORAGE_LINK.get()));
        }
    };

    public static final ItemGroup LOLI_RECIPE = new ItemGroup(ItemGroup.GROUPS.length, "itemGroup.loliRecipe") {
        @Override
        public ItemStack createIcon() {
            return UpgradeType.NETHER_STAR.stack(UpgradeType.NETHER_STAR.maxLevel);
        }

        @Override
        public void fill(NonNullList<ItemStack> items) {
            for (UpgradeType t : UpgradeType.values()) {
                for (int tier = 1; tier <= t.maxLevel; tier++) items.add(t.stack(tier));
            }
        }
    };

    /** 触发类加载：静态初始化时两个物品栏就被创建（1.16.5 无需注册）。 */
    public static void init() {
        // 无副作用：调用即触发 <clinit>。
    }

    private ModCreativeTabs() {}
}
