package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.item.AddonItem;
import com.anotherstar.lolipickaxe.item.BugEntityClearItem;
import com.anotherstar.lolipickaxe.item.LoliCardAlbumItem;
import com.anotherstar.lolipickaxe.item.LoliCardItem;
import com.anotherstar.lolipickaxe.item.LoliDispersalItem;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.LoliRecordItem;
import com.anotherstar.lolipickaxe.item.OnlineCardItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.sound.ModSounds;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.Unbreakable;

public class ModItems {

    /**
     * 1.21.1：所有用自定义 NBT（DataComponents.CUSTOM_DATA）的萝莉物品必须显式挂上该组件，
     * 否则 set(DataComponents.CUSTOM_DATA, ...) 不生效，升级/伤害储存/储物页会全部丢失。
     * 详见 ports/DATA-COMPONENTS.md。
     */
    private static Item.Properties dataProps(Item.Properties props) {
        return props.component(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
    }

    /** 萝莉镐耐久无限：显式挂 Unbreakable 组件，否则 1.21.x 的 0 耐久镐挖一下就损坏消失。 */
    private static Item.Properties unbreakableProps(Item.Properties props) {
        return dataProps(props).component(net.minecraft.core.component.DataComponents.UNBREAKABLE, new Unbreakable(true));
    }

    /**
     * 1.21.4 的 Item 构造器要求 Item.Properties 已经设置注册 id（否则抛 "Item id not set"）。
     * Fabric 的 Reg.of 是「先构造后注册」，所以必须在 new XxxItem(...) 之前就把 id 设好。
     */
    private static Item.Properties itemProps(String name, Item.Properties props) {
        return props.setId(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.ITEM,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                        com.anotherstar.lolipickaxe.LoliPickaxe.MODID, name)));
    }

    public static final Reg<Item> LOLI_PICKAXE = Reg.of(BuiltInRegistries.ITEM, "loli_pickaxe",
            new LoliPickaxeItem(unbreakableProps(itemProps("loli_pickaxe", new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()))));

    public static final Reg<Item> SMALL_LOLI_PICKAXE = Reg.of(BuiltInRegistries.ITEM, "small_loli_pickaxe",
            new SmallLoliPickaxeItem(unbreakableProps(itemProps("small_loli_pickaxe", new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant()))));

    public static final Reg<Item> COAL_ADDON = addon(UpgradeType.COAL);
    public static final Reg<Item> IRON_ADDON = addon(UpgradeType.IRON);
    public static final Reg<Item> GOLD_ADDON = addon(UpgradeType.GOLD);
    public static final Reg<Item> REDSTONE_ADDON = addon(UpgradeType.REDSTONE);
    public static final Reg<Item> LAPIS_ADDON = addon(UpgradeType.LAPIS);
    public static final Reg<Item> DIAMOND_ADDON = addon(UpgradeType.DIAMOND);
    public static final Reg<Item> EMERALD_ADDON = addon(UpgradeType.EMERALD);
    public static final Reg<Item> OBSIDIAN_ADDON = addon(UpgradeType.OBSIDIAN);
    public static final Reg<Item> GLOW_ADDON = addon(UpgradeType.GLOW);
    public static final Reg<Item> QUARTZ_ADDON = addon(UpgradeType.QUARTZ);
    public static final Reg<Item> NETHER_STAR_ADDON = addon(UpgradeType.NETHER_STAR);
    public static final Reg<Item> AUTO_FURNACE_ADDON = addon(UpgradeType.AUTO_FURNACE);
    public static final Reg<Item> FLY_ADDON = addon(UpgradeType.FLY);
    public static final Reg<Item> ENTITY_SOUL_ADDON = addon(UpgradeType.ENTITY_SOUL);
    public static final Reg<Item> FACTORIAL_ADDON = addon(UpgradeType.FACTORIAL);

    public static final Reg<Item> LOLI_CARD = Reg.of(BuiltInRegistries.ITEM, "loli_card",
            new LoliCardItem(dataProps(itemProps("loli_card", new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)))));
    public static final Reg<Item> LOLI_CARD_ALBUM = Reg.of(BuiltInRegistries.ITEM, "loli_card_album",
            new LoliCardAlbumItem(dataProps(itemProps("loli_card_album", new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)))));
    public static final Reg<Item> LOLI_CARD_ONLINE = Reg.of(BuiltInRegistries.ITEM, "loli_card_online",
            new OnlineCardItem(dataProps(itemProps("loli_card_online", new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)))));
    public static final Reg<Item> LOLI_RECORD = Reg.of(BuiltInRegistries.ITEM, "loli_record",
            new LoliRecordItem(15, ModSounds.LOLI_RECORD.get(), itemProps("loli_record", new Item.Properties().stacksTo(1).rarity(Rarity.RARE)), 1244));
    public static final Reg<Item> LOLI_DISPERSAL = Reg.of(BuiltInRegistries.ITEM, "loli_dispersal",
            new LoliDispersalItem(dataProps(itemProps("loli_dispersal", new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)))));
    public static final Reg<Item> BUG_ENTITY_CLEAR = Reg.of(BuiltInRegistries.ITEM, "bug_entity_clear",
            new BugEntityClearItem(dataProps(itemProps("bug_entity_clear", new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)))));
    public static final Reg<Item> MAGIC_KEY = Reg.of(BuiltInRegistries.ITEM, "magic_key",
            new Item(itemProps("magic_key", new Item.Properties().stacksTo(1))));

    public static final Reg<Item> LOLI_SPAWN_EGG = Reg.of(BuiltInRegistries.ITEM, "loli_spawn_egg",
            // 1.21.4：SpawnEggItem 构造函数移除颜色参数，改为实体类型自带/组件。
            new net.minecraft.world.item.SpawnEggItem(ModEntities.LOLI.get(),
                    itemProps("loli_spawn_egg", new Item.Properties())));

    private static Reg<Item> addon(UpgradeType type) {
        return Reg.of(BuiltInRegistries.ITEM, type.itemName,
                new AddonItem(type, itemProps(type.itemName, new Item.Properties().stacksTo(64))));
    }

    public static void bootstrap() {}

    private ModItems() {}
}
