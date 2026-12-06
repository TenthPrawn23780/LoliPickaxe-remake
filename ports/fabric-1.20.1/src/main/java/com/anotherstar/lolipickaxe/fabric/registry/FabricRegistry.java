package com.anotherstar.lolipickaxe.fabric.registry;

import com.anotherstar.lolipickaxe.api.LoliRegistry;
import com.anotherstar.lolipickaxe.api.Constants;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Fabric 注册表适配：用 Registry.register 直接注册，不依赖 DeferredRegister。
 *
 * <p>注册名必须与 Forge 版完全一致（见主工程 registry/ModItems、ModBlocks、ModEntities），
 * 否则共享源码里按 id 查找的逻辑（气体/流体/卡片）会失效。</p>
 */
public final class FabricRegistry implements LoliRegistry {

    public static final FabricRegistry INSTANCE = new FabricRegistry();

    private Item smallLoliPickaxe;
    private Item loliPickaxe;
    private Item entitySoulAddon;
    private Block storageLink;
    private EntityType<LoliEntity> loliEntity;

    private FabricRegistry() {}

    private static ResourceLocation id(String path) {
        return new ResourceLocation(Constants.MODID, path);
    }

    /** 在 Fabric 初始化阶段调用，完成全部注册。 */
    public void registerAll() {
        // 注册顺序与 Forge 版一致；具体 Item/Block 构造参数参照主工程 registry 包。
        smallLoliPickaxe = Registry.register(Registries.ITEM, id("small_loli_pickaxe"),
                new com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem(new Item.Properties().stacksTo(1)));
        loliPickaxe = Registry.register(Registries.ITEM, id("loli_pickaxe"),
                new com.anotherstar.lolipickaxe.item.LoliPickaxeItem(new Item.Properties().stacksTo(1)));
        entitySoulAddon = Registry.register(Registries.ITEM, id("entity_soul_addon"),
                new com.anotherstar.lolipickaxe.item.AddonItem(
                        com.anotherstar.lolipickaxe.item.UpgradeType.ENTITY_SOUL));
        storageLink = Registry.register(Registries.BLOCK, id("storage_link_block"),
                new com.anotherstar.lolipickaxe.link.StorageLinkBlock(
                net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()));
        loliEntity = EntityType.Builder.of(LoliEntity::new, net.minecraft.world.entity.MobCategory.MISC)
                .sized(0.6F, 0.8F)
                .build(id("loli").toString());
        Registry.register(Registries.ENTITY_TYPE, id("loli"), loliEntity);
    }

    @Override public Item smallLoliPickaxe() { return smallLoliPickaxe; }
    @Override public Item loliPickaxe() { return loliPickaxe; }
    @Override public Item entitySoulAddon() { return entitySoulAddon; }
    @Override public Block storageLink() { return storageLink; }
    @Override public EntityType<LoliEntity> loliEntity() { return loliEntity; }
}
