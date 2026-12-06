package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.api.LoliRegistry;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import com.anotherstar.lolipickaxe.registry.ModBlocks;
import com.anotherstar.lolipickaxe.registry.ModEntities;
import com.anotherstar.lolipickaxe.registry.ModItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** 1.20.1 Forge 注册表实现：直接转发到 DeferredRegister 的 RegistryObject。 */
public final class ForgeRegistry implements LoliRegistry {

    public static final ForgeRegistry INSTANCE = new ForgeRegistry();

    private ForgeRegistry() {}

    @Override public Item smallLoliPickaxe() { return ModItems.SMALL_LOLI_PICKAXE.get(); }
    @Override public Item loliPickaxe() { return ModItems.LOLI_PICKAXE.get(); }
    @Override public Item entitySoulAddon() { return ModItems.ENTITY_SOUL_ADDON.get(); }
    @Override public Block storageLink() { return ModBlocks.STORAGE_LINK.get(); }
    @Override public EntityType<LoliEntity> loliEntity() { return ModEntities.LOLI.get(); }
}
