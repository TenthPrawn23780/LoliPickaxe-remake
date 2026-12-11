package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.api.LoliRegistry;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.item.Item;
import net.minecraft.block.Block;

/**
 * 1.16.5 Forge 注册表实现：把 DeferredRegister 的 RegistryObject 暴露给共享层。
 * 注册尚未完成时返回 null，调用方 LoliRegistryHolder 明确允许 null。
 */
public final class ForgeRegistry implements LoliRegistry {

    public static final ForgeRegistry INSTANCE = new ForgeRegistry();

    private ForgeRegistry() {}

    @Override public Item smallLoliPickaxe() { return com.anotherstar.lolipickaxe.registry.ModItems.SMALL_LOLI_PICKAXE.get(); }
    @Override public Item loliPickaxe() { return com.anotherstar.lolipickaxe.registry.ModItems.LOLI_PICKAXE.get(); }
    @Override public Item entitySoulAddon() { return com.anotherstar.lolipickaxe.registry.ModItems.ENTITY_SOUL_ADDON.get(); }
    @Override public Block storageLink() { return com.anotherstar.lolipickaxe.registry.ModBlocks.STORAGE_LINK.get(); }
    @Override public EntityType<LoliEntity> loliEntity() { return com.anotherstar.lolipickaxe.registry.ModEntities.LOLI.get(); }
}
