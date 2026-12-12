package com.anotherstar.lolipickaxe.registry;

import net.minecraft.nbt.CompoundTag;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

public class ModCreativeTabs {

    public static final Reg<CreativeModeTab> LOLI = Reg.of(BuiltInRegistries.CREATIVE_MODE_TAB, "loli",
            CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                    .title(Component.translatable("itemGroup.loli"))
                    .icon(() -> new ItemStack(ModItems.LOLI_PICKAXE.get()))
                    .displayItems((params, out) -> {
                        out.accept(new ItemStack(ModItems.SMALL_LOLI_PICKAXE.get()));
                        out.accept(SmallLoliPickaxeItem.maxedStack(ModItems.SMALL_LOLI_PICKAXE.get()));
                        out.accept(SmallLoliPickaxeItem.maxedStack(ModItems.LOLI_PICKAXE.get()));
                        for (com.anotherstar.lolipickaxe.item.LoliCards.Card card
                                : com.anotherstar.lolipickaxe.item.LoliCards.cards()) {
                            ItemStack cardStack = new ItemStack(ModItems.LOLI_CARD.get());
                            CompoundTag cardTag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(cardStack);
                            cardTag.putString("picture", card.id());
                            com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(cardStack, cardTag);
                            out.accept(cardStack);
                        }
                        for (String group : com.anotherstar.lolipickaxe.item.LoliCards.groups()) {
                            ItemStack album = new ItemStack(ModItems.LOLI_CARD_ALBUM.get());
                            CompoundTag albumTag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(album);
                            albumTag.putString("PictureGroup", group);
                            com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(album, albumTag);
                            out.accept(album);
                        }
                        out.accept(new ItemStack(ModItems.LOLI_CARD_ONLINE.get()));
                        out.accept(new ItemStack(ModItems.LOLI_RECORD.get()));
                        out.accept(new ItemStack(ModItems.LOLI_DISPERSAL.get()));
                        out.accept(new ItemStack(ModItems.BUG_ENTITY_CLEAR.get()));
                        out.accept(new ItemStack(ModItems.MAGIC_KEY.get()));
                        out.accept(new ItemStack(ModItems.LOLI_SPAWN_EGG.get()));
                        out.accept(new ItemStack(ModBlocks.LOLI_ALTAR.get()));
                        out.accept(new ItemStack(ModBlocks.PASSWORD_WORKBENCH.get()));
                        out.accept(new ItemStack(ModBlocks.LOLI_BLUE_SCREEN_TNT.get()));
                        out.accept(new ItemStack(ModBlocks.LOLI_EXIT_TNT.get()));
                        out.accept(new ItemStack(ModBlocks.LOLI_FAIL_RESPOND_TNT.get()));
                        out.accept(new ItemStack(ModBlocks.STORAGE_LINK.get()));
                    })
                    .build());

    public static final Reg<CreativeModeTab> LOLI_RECIPE = Reg.of(BuiltInRegistries.CREATIVE_MODE_TAB, "loli_recipe",
            CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                    .title(Component.translatable("itemGroup.loliRecipe"))
                    .icon(() -> UpgradeType.NETHER_STAR.stack(UpgradeType.NETHER_STAR.maxLevel))
                    .displayItems((params, out) -> {
                        for (UpgradeType t : UpgradeType.values()) {
                            for (int tier = 1; tier <= t.maxLevel; tier++) out.accept(t.stack(tier));
                        }
                    })
                    .build());

    public static void bootstrap() {}

    private ModCreativeTabs() {}
}
