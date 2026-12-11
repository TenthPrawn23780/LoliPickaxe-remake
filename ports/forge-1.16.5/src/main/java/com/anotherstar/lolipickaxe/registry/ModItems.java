package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.item.Item;
import net.minecraft.item.Rarity;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.EnumMap;
import java.util.Map;

/**
 * 物品注册表。
 *
 * <p>1.16.5 用 {@link DeferredRegister} + {@link RegistryObject}；主类把
 * {@link #ITEMS} 挂到 mod 事件总线上即可完成注册。</p>
 */
public final class ModItems {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, LoliPickaxe.MODID);

    /** 普通萝莉：不可堆叠（每把都有独立的升级 NBT）。 */
    public static final RegistryObject<Item> SMALL_LOLI_PICKAXE = ITEMS.register("small_loli_pickaxe",
            () -> new SmallLoliPickaxeItem(new Item.Properties().maxStackSize(1).rarity(Rarity.RARE)));

    /** 氪金萝莉：神器。 */
    public static final RegistryObject<Item> LOLI_PICKAXE = ITEMS.register("loli_pickaxe",
            () -> new LoliPickaxeItem(new Item.Properties().maxStackSize(1).rarity(Rarity.EPIC)));

    /** 在线卡：物品 NBT 保存图片地址，地址由 UpdateCardUrlPacket 写入。 */
    public static final RegistryObject<Item> ONLINE_CARD = ITEMS.register("online_card",
            () -> new com.anotherstar.lolipickaxe.item.OnlineCardItem(
                    new Item.Properties().maxStackSize(1).rarity(Rarity.UNCOMMON)));

    /** 实体清理道具：清除附近卡住/异常的萝莉实体。 */
    public static final RegistryObject<Item> BUG_ENTITY_CLEAR = ITEMS.register("bug_entity_clear",
            () -> new com.anotherstar.lolipickaxe.item.BugEntityClearItem(
                    new Item.Properties().maxStackSize(1).rarity(Rarity.UNCOMMON)));

    /** 升级材料：名字必须与 {@link UpgradeType#itemName} 完全一致，否则升级无法获取。 */
    private static final Map<UpgradeType, RegistryObject<Item>> ADDONS =
            new EnumMap<UpgradeType, RegistryObject<Item>>(UpgradeType.class);

    private static final RegistryObject<Item> ENTITY_SOUL_ADDON_HOLDER;
    static {
        // 15 个升级材料全部按 maxLevel 设置耐久，用 damage = 档位-1 表示等级。
        for (final UpgradeType type : UpgradeType.values()) {
            RegistryObject<Item> holder = ITEMS.register(type.itemName,
                    () -> new Item(new Item.Properties().maxStackSize(1).maxDamage(type.maxLevel)
                            .rarity(Rarity.UNCOMMON)));
            ADDONS.put(type, holder);
        }
        ENTITY_SOUL_ADDON_HOLDER = ADDONS.get(UpgradeType.ENTITY_SOUL);
    }

    /** 供 ForgeRegistry 桥接使用。 */
    public static final RegistryObject<Item> ENTITY_SOUL_ADDON = ENTITY_SOUL_ADDON_HOLDER;

    /** 按升级类型取材料物品（注册完成后才有效）。 */
    public static Item addonOf(UpgradeType type) {
        RegistryObject<Item> holder = ADDONS.get(type);
        return holder == null ? null : holder.get();
    }

    private ModItems() {}
}
