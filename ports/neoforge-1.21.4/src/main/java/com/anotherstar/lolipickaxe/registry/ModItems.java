package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.api.Constants;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public class ModItems {

    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(Constants.MODID);

    /**
     * 1.21.1：物品数据全部走 DataComponents。
     * 所有萝莉物品必须显式挂上 CUSTOM_DATA 组件，否则 set(DataComponents.CUSTOM_DATA, ...) 不生效，
     * 升级/伤害储存/储物页会全部丢失。详见 ports/DATA-COMPONENTS.md。
     */
    private static Item.Properties dataProps(Item.Properties props) {
        return props.component(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
    }

    public static final DeferredItem<Item> LOLI_PICKAXE = ITEMS.register("loli_pickaxe",
            () -> new com.anotherstar.lolipickaxe.item.LoliPickaxeItem(
                    dataProps(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant())));

    public static final DeferredItem<Item> SMALL_LOLI_PICKAXE = ITEMS.register("small_loli_pickaxe",
            () -> new com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem(
                    dataProps(new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant())));

    public static final DeferredItem<Item> COAL_ADDON = addon(UpgradeType.COAL);
    public static final DeferredItem<Item> IRON_ADDON = addon(UpgradeType.IRON);
    public static final DeferredItem<Item> GOLD_ADDON = addon(UpgradeType.GOLD);
    public static final DeferredItem<Item> REDSTONE_ADDON = addon(UpgradeType.REDSTONE);
    public static final DeferredItem<Item> LAPIS_ADDON = addon(UpgradeType.LAPIS);
    public static final DeferredItem<Item> DIAMOND_ADDON = addon(UpgradeType.DIAMOND);
    public static final DeferredItem<Item> EMERALD_ADDON = addon(UpgradeType.EMERALD);
    public static final DeferredItem<Item> OBSIDIAN_ADDON = addon(UpgradeType.OBSIDIAN);
    public static final DeferredItem<Item> GLOW_ADDON = addon(UpgradeType.GLOW);
    public static final DeferredItem<Item> QUARTZ_ADDON = addon(UpgradeType.QUARTZ);
    public static final DeferredItem<Item> NETHER_STAR_ADDON = addon(UpgradeType.NETHER_STAR);
    public static final DeferredItem<Item> AUTO_FURNACE_ADDON = addon(UpgradeType.AUTO_FURNACE);
    public static final DeferredItem<Item> FLY_ADDON = addon(UpgradeType.FLY);
    public static final DeferredItem<Item> ENTITY_SOUL_ADDON = addon(UpgradeType.ENTITY_SOUL);
    public static final DeferredItem<Item> FACTORIAL_ADDON = addon(UpgradeType.FACTORIAL);

    public static final DeferredItem<Item> LOLI_CARD = ITEMS.register("loli_card",
            () -> new com.anotherstar.lolipickaxe.item.LoliCardItem(
                    dataProps(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON))));
    public static final DeferredItem<Item> LOLI_CARD_ALBUM = ITEMS.register("loli_card_album",
            () -> new com.anotherstar.lolipickaxe.item.LoliCardAlbumItem(
                    dataProps(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON))));
    public static final DeferredItem<Item> LOLI_CARD_ONLINE = ITEMS.register("loli_card_online",
            () -> new com.anotherstar.lolipickaxe.item.OnlineCardItem(
                    dataProps(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON))));
    public static final DeferredItem<Item> LOLI_RECORD = ITEMS.register("loli_record",
            () -> new com.anotherstar.lolipickaxe.item.LoliRecordItem(15,
                    com.anotherstar.lolipickaxe.sound.ModSounds.LOLI_RECORD.get(),
                    new Item.Properties().stacksTo(1).rarity(Rarity.RARE), 1244));
    public static final DeferredItem<Item> LOLI_DISPERSAL = ITEMS.register("loli_dispersal",
            () -> new com.anotherstar.lolipickaxe.item.LoliDispersalItem(
                    new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> BUG_ENTITY_CLEAR = ITEMS.register("bug_entity_clear",
            () -> new com.anotherstar.lolipickaxe.item.BugEntityClearItem(
                    new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> MAGIC_KEY = ITEMS.register("magic_key",
            () -> new Item(new Item.Properties().stacksTo(1)));

    // 1.21.1：ForgeSpawnEggItem 的第一参数是 RegistryObject/Holder<EntityType<?>>，
    // 不再是 Supplier；资源路径 loli_spawn_egg 保持不变。
    public static final DeferredItem<Item> LOLI_SPAWN_EGG = ITEMS.register("loli_spawn_egg",
            // 1.21.4：NeoForge 移除了 DeferredSpawnEggItem，改用原版 SpawnEggItem（颜色参数已移除）。
            () -> new net.minecraft.world.item.SpawnEggItem(ModEntities.LOLI.get(), new Item.Properties()));

    private static DeferredItem<Item> addon(UpgradeType type) {
        return ITEMS.register(type.itemName, () -> new com.anotherstar.lolipickaxe.item.AddonItem(type));
    }

    private ModItems() {}
}
