package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.api.Constants;
import com.anotherstar.lolipickaxe.api.ItemDataHolder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

public class ModCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Constants.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> LOLI = TABS.register("loli", () ->
            CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                    .title(Component.translatable("itemGroup.loli"))
                    .icon(() -> new ItemStack(ModItems.LOLI_PICKAXE.get()))
                    .displayItems((params, out) -> {
                        // 无升级的普通萝莉放最前，确保 JEI 一定把它作为独立条目展示。
                        out.accept(new ItemStack(ModItems.SMALL_LOLI_PICKAXE.get()));
                        out.accept(com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem.maxedStack(
                                ModItems.SMALL_LOLI_PICKAXE.get()));
                        out.accept(com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem.maxedStack(
                                ModItems.LOLI_PICKAXE.get()));
                        for (com.anotherstar.lolipickaxe.item.LoliCards.Card card
                                : com.anotherstar.lolipickaxe.item.LoliCards.cards()) {
                            ItemStack cardStack = new ItemStack(ModItems.LOLI_CARD.get());
                            // 1.21.1：getOrCreateTag() 已移除，走 ItemDataHolder 读-改-写。
                            CompoundTag tag = ItemDataHolder.get().editableTag(cardStack);
                            tag.putString("picture", card.id());
                            ItemDataHolder.get().setTag(cardStack, tag);
                            out.accept(cardStack);
                        }
                        for (String group : com.anotherstar.lolipickaxe.item.LoliCards.groups()) {
                            ItemStack album = new ItemStack(ModItems.LOLI_CARD_ALBUM.get());
                            CompoundTag tag = ItemDataHolder.get().editableTag(album);
                            tag.putString("PictureGroup", group);
                            ItemDataHolder.get().setTag(album, tag);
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

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> LOLI_RECIPE = TABS.register("loli_recipe", () ->
            CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                    .title(Component.translatable("itemGroup.loliRecipe"))
                    .icon(() -> com.anotherstar.lolipickaxe.item.UpgradeType.NETHER_STAR.stack(
                            com.anotherstar.lolipickaxe.item.UpgradeType.NETHER_STAR.maxLevel))
                    .displayItems((params, out) -> {
                        for (com.anotherstar.lolipickaxe.item.UpgradeType t
                                : com.anotherstar.lolipickaxe.item.UpgradeType.values()) {
                            for (int tier = 1; tier <= t.maxLevel; tier++) out.accept(t.stack(tier));
                        }
                    })
                    .build());

    private ModCreativeTabs() {}
}
