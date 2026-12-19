package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.api.Constants;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.Unbreakable;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {

    // NeoForge 1.21.1：物品注册用 DeferredRegister.createItems，元素类型是 DeferredItem。
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Constants.MODID);

    /**
     * 1.21.1：物品数据全部走 DataComponents。
     * 所有萝莉物品必须显式挂上 CUSTOM_DATA 组件，否则 set(DataComponents.CUSTOM_DATA, ...) 不生效，
     * 升级/伤害储存/储物页会全部丢失。详见 ports/DATA-COMPONENTS.md。
     */
    private static Item.Properties dataProps(Item.Properties props) {
        return props.component(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
    }

    /** 萝莉镐耐久无限：显式挂 Unbreakable 组件，否则 1.21.x 的 0 耐久镐挖一下就损坏消失。 */
    private static Item.Properties unbreakableProps(Item.Properties props) {
        return dataProps(props).component(net.minecraft.core.component.DataComponents.UNBREAKABLE, new Unbreakable(true));
    }

    public static final DeferredItem<Item> LOLI_PICKAXE = ITEMS.registerItem("loli_pickaxe",
            com.anotherstar.lolipickaxe.item.LoliPickaxeItem::new,
            unbreakableProps(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));

    public static final DeferredItem<Item> SMALL_LOLI_PICKAXE = ITEMS.registerItem("small_loli_pickaxe",
            com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem::new,
            unbreakableProps(new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant()));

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

    public static final DeferredItem<Item> LOLI_CARD = ITEMS.registerItem("loli_card",
            com.anotherstar.lolipickaxe.item.LoliCardItem::new,
            dataProps(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<Item> LOLI_CARD_ALBUM = ITEMS.registerItem("loli_card_album",
            com.anotherstar.lolipickaxe.item.LoliCardAlbumItem::new,
            dataProps(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<Item> LOLI_CARD_ONLINE = ITEMS.registerItem("loli_card_online",
            com.anotherstar.lolipickaxe.item.OnlineCardItem::new,
            dataProps(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<Item> LOLI_RECORD = ITEMS.registerItem("loli_record",
            props -> new com.anotherstar.lolipickaxe.item.LoliRecordItem(15,
                    com.anotherstar.lolipickaxe.sound.ModSounds.LOLI_RECORD_EVENT, props, 1244),
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    public static final DeferredItem<Item> LOLI_DISPERSAL = ITEMS.registerItem("loli_dispersal",
            com.anotherstar.lolipickaxe.item.LoliDispersalItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));

    public static final DeferredItem<Item> BUG_ENTITY_CLEAR = ITEMS.registerItem("bug_entity_clear",
            com.anotherstar.lolipickaxe.item.BugEntityClearItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    public static final DeferredItem<Item> MAGIC_KEY = ITEMS.registerItem("magic_key",
            Item::new, new Item.Properties().stacksTo(1));

    /**
     * 刷怪蛋：1.21.1 原版 SpawnEggItem 直接接收 EntityType，NeoForge 不需要 DeferredSpawnEggItem。
     * 资源路径 loli_spawn_egg 保持不变。
     */
    public static final DeferredItem<Item> LOLI_SPAWN_EGG = ITEMS.registerItem("loli_spawn_egg",
            props -> new SpawnEggItem(ModEntities.LOLI.get(), 0xFF88AA, 0xFFFFFF, props),
            new Item.Properties());

    /**
     * 升级材料：源本用 stacksTo(64) + damage 存档位（不设 durability，避免出现耐久条）。
     * AddonItem 在自己的构造器里决定 Properties，所以这里忽略传入的 Properties。
     */
    private static DeferredItem<Item> addon(UpgradeType type) {
        return ITEMS.registerItem(type.itemName, props -> new com.anotherstar.lolipickaxe.item.AddonItem(type),
                new Item.Properties());
    }

    private ModItems() {}
}
