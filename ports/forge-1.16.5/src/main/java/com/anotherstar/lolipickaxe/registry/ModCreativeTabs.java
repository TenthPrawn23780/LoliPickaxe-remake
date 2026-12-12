package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB.location(), LoliPickaxe.MODID);

    public static final RegistryObject<CreativeModeTab> LOLI = TABS.register("loli", () ->
            CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                    .title(Component.translatable("itemGroup.loli"))
                    .icon(() -> new ItemStack(ModItems.LOLI_PICKAXE.get()))
                    .displayItems((params, out) -> {
                        // 无升级的普通萝莉放最前，确保 JEI 一定把它作为独立条目展示。
                        out.accept(new ItemStack(ModItems.SMALL_LOLI_PICKAXE.get()));
                        out.accept(SmallLoliPickaxeItem.maxedStack(ModItems.SMALL_LOLI_PICKAXE.get()));
                        out.accept(SmallLoliPickaxeItem.maxedStack(ModItems.LOLI_PICKAXE.get()));
                        for (com.anotherstar.lolipickaxe.item.LoliCards.Card card
                                : com.anotherstar.lolipickaxe.item.LoliCards.cards()) {
                            ItemStack cardStack = new ItemStack(ModItems.LOLI_CARD.get());
                            cardStack.getOrCreateTag().putString("picture", card.id());
                            out.accept(cardStack);
                        }
                        for (String group : com.anotherstar.lolipickaxe.item.LoliCards.groups()) {
                            ItemStack album = new ItemStack(ModItems.LOLI_CARD_ALBUM.get());
                            album.getOrCreateTag().putString("PictureGroup", group);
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

    public static final RegistryObject<CreativeModeTab> LOLI_RECIPE = TABS.register("loli_recipe", () ->
            CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                    .title(Component.translatable("itemGroup.loliRecipe"))
                    .icon(() -> UpgradeType.NETHER_STAR.stack(UpgradeType.NETHER_STAR.maxLevel))
                    .displayItems((params, out) -> {
                        for (UpgradeType t : UpgradeType.values()) {
                            for (int tier = 1; tier <= t.maxLevel; tier++) out.accept(t.stack(tier));
                        }
                    })
                    .build());

    private ModCreativeTabs() {}
}
