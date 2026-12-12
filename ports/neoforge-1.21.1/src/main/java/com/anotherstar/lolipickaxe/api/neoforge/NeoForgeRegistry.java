package com.anotherstar.lolipickaxe.api.neoforge;

import com.anotherstar.lolipickaxe.api.LoliRegistry;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import com.anotherstar.lolipickaxe.registry.ModBlocks;
import com.anotherstar.lolipickaxe.registry.ModEntities;
import com.anotherstar.lolipickaxe.registry.ModItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** NeoForge 注册表实现：直接转发到 DeferredItem / DeferredBlock / DeferredHolder。 */
public final class NeoForgeRegistry implements LoliRegistry {

    public static final NeoForgeRegistry INSTANCE = new NeoForgeRegistry();

    private NeoForgeRegistry() {}

    @Override public Item smallLoliPickaxe() { return ModItems.SMALL_LOLI_PICKAXE.get(); }
    @Override public Item loliPickaxe() { return ModItems.LOLI_PICKAXE.get(); }
    @Override public Item entitySoulAddon() { return ModItems.ENTITY_SOUL_ADDON.get(); }
    @Override public Block storageLink() { return ModBlocks.STORAGE_LINK.get(); }
    @Override public EntityType<LoliEntity> loliEntity() { return ModEntities.LOLI.get(); }
}
