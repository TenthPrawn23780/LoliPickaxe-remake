package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.api.Constants;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(Registries.ITEM, Constants.MODID);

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

    public static final RegistryObject<Item> LOLI_PICKAXE = ITEMS.register("loli_pickaxe",
            () -> new com.anotherstar.lolipickaxe.item.LoliPickaxeItem(
                    unbreakableProps(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant())));

    public static final RegistryObject<Item> SMALL_LOLI_PICKAXE = ITEMS.register("small_loli_pickaxe",
            () -> new com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem(
                    unbreakableProps(new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant())));

    public static final RegistryObject<Item> COAL_ADDON = addon(UpgradeType.COAL);
    public static final RegistryObject<Item> IRON_ADDON = addon(UpgradeType.IRON);
    public static final RegistryObject<Item> GOLD_ADDON = addon(UpgradeType.GOLD);
    public static final RegistryObject<Item> REDSTONE_ADDON = addon(UpgradeType.REDSTONE);
    public static final RegistryObject<Item> LAPIS_ADDON = addon(UpgradeType.LAPIS);
    public static final RegistryObject<Item> DIAMOND_ADDON = addon(UpgradeType.DIAMOND);
    public static final RegistryObject<Item> EMERALD_ADDON = addon(UpgradeType.EMERALD);
    public static final RegistryObject<Item> OBSIDIAN_ADDON = addon(UpgradeType.OBSIDIAN);
    public static final RegistryObject<Item> GLOW_ADDON = addon(UpgradeType.GLOW);
    public static final RegistryObject<Item> QUARTZ_ADDON = addon(UpgradeType.QUARTZ);
    public static final RegistryObject<Item> NETHER_STAR_ADDON = addon(UpgradeType.NETHER_STAR);
    public static final RegistryObject<Item> AUTO_FURNACE_ADDON = addon(UpgradeType.AUTO_FURNACE);
    public static final RegistryObject<Item> FLY_ADDON = addon(UpgradeType.FLY);
    public static final RegistryObject<Item> ENTITY_SOUL_ADDON = addon(UpgradeType.ENTITY_SOUL);
    public static final RegistryObject<Item> FACTORIAL_ADDON = addon(UpgradeType.FACTORIAL);

    public static final RegistryObject<Item> LOLI_CARD = ITEMS.register("loli_card",
            () -> new com.anotherstar.lolipickaxe.item.LoliCardItem(
                    dataProps(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON))));
    public static final RegistryObject<Item> LOLI_CARD_ALBUM = ITEMS.register("loli_card_album",
            () -> new com.anotherstar.lolipickaxe.item.LoliCardAlbumItem(
                    dataProps(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON))));
    public static final RegistryObject<Item> LOLI_CARD_ONLINE = ITEMS.register("loli_card_online",
            () -> new com.anotherstar.lolipickaxe.item.OnlineCardItem(
                    dataProps(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON))));
    public static final RegistryObject<Item> LOLI_RECORD = ITEMS.register("loli_record",
            () -> new com.anotherstar.lolipickaxe.item.LoliRecordItem(15,
                    com.anotherstar.lolipickaxe.sound.ModSounds.LOLI_RECORD_EVENT,
                    new Item.Properties().stacksTo(1).rarity(Rarity.RARE), 1244));
    public static final RegistryObject<Item> LOLI_DISPERSAL = ITEMS.register("loli_dispersal",
            () -> new com.anotherstar.lolipickaxe.item.LoliDispersalItem(
                    new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> BUG_ENTITY_CLEAR = ITEMS.register("bug_entity_clear",
            () -> new com.anotherstar.lolipickaxe.item.BugEntityClearItem(
                    new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> MAGIC_KEY = ITEMS.register("magic_key",
            () -> new Item(new Item.Properties().stacksTo(1)));

    // 1.21.1：ForgeSpawnEggItem 的第一参数是 RegistryObject/Holder<EntityType<?>>，
    // 不再是 Supplier；资源路径 loli_spawn_egg 保持不变。
    public static final RegistryObject<Item> LOLI_SPAWN_EGG = ITEMS.register("loli_spawn_egg",
            () -> new net.minecraftforge.common.ForgeSpawnEggItem(ModEntities.LOLI,
                    0xFF88AA, 0xFFFFFF, new Item.Properties()));

    private static RegistryObject<Item> addon(UpgradeType type) {
        return ITEMS.register(type.itemName, () -> new com.anotherstar.lolipickaxe.item.AddonItem(type));
    }

    private ModItems() {}
}
