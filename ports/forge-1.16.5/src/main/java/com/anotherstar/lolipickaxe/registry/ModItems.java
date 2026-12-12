package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.item.AddonItem;
import com.anotherstar.lolipickaxe.item.BugEntityClearItem;
import com.anotherstar.lolipickaxe.item.LoliDispersalItem;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.LoliRecordItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import com.anotherstar.lolipickaxe.sound.ModSounds;
import net.minecraft.item.Item;
import net.minecraft.item.Rarity;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.fml.RegistryObject;

public class ModItems {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, LoliPickaxe.MODID);

    public static final RegistryObject<Item> LOLI_PICKAXE = ITEMS.register("loli_pickaxe",
            () -> new LoliPickaxeItem(new Item.Properties().maxStackSize(1).rarity(Rarity.EPIC).isImmuneToFire()));

    public static final RegistryObject<Item> SMALL_LOLI_PICKAXE = ITEMS.register("small_loli_pickaxe",
            () -> new SmallLoliPickaxeItem(new Item.Properties().maxStackSize(1).rarity(Rarity.RARE).isImmuneToFire()));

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

    public static final RegistryObject<Item> LOLI_CARD = ITEMS.register("loli_card", () -> new com.anotherstar.lolipickaxe.item.LoliCardItem(new Item.Properties().maxStackSize(1).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> LOLI_CARD_ALBUM = ITEMS.register("loli_card_album", () -> new com.anotherstar.lolipickaxe.item.LoliCardAlbumItem(new Item.Properties().maxStackSize(1).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> LOLI_CARD_ONLINE = ITEMS.register("loli_card_online", () -> new com.anotherstar.lolipickaxe.item.OnlineCardItem(new Item.Properties().maxStackSize(1).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> LOLI_RECORD = ITEMS.register("loli_record",
            () -> new LoliRecordItem(15, ModSounds.LOLI_RECORD_EVENT, new Item.Properties().maxStackSize(1).rarity(Rarity.RARE), 1244));
    public static final RegistryObject<Item> LOLI_DISPERSAL = ITEMS.register("loli_dispersal",
            () -> new LoliDispersalItem(new Item.Properties().maxStackSize(16).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> BUG_ENTITY_CLEAR = ITEMS.register("bug_entity_clear",
            () -> new BugEntityClearItem(new Item.Properties().maxStackSize(1).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> MAGIC_KEY = ITEMS.register("magic_key", () -> new Item(new Item.Properties().maxStackSize(1)));

    public static final RegistryObject<Item> LOLI_SPAWN_EGG = ITEMS.register("loli_spawn_egg",
            () -> new net.minecraftforge.common.ForgeSpawnEggItem(ModEntities.LOLI, 0xFF88AA, 0xFFFFFF, new Item.Properties()));

    private static RegistryObject<Item> addon(UpgradeType type) {
        return ITEMS.register(type.itemName, () -> new AddonItem(type));
    }

    private ModItems() {}
}
