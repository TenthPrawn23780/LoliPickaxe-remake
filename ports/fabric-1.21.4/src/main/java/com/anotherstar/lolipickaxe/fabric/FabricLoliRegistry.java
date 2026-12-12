package com.anotherstar.lolipickaxe.fabric;

import com.anotherstar.lolipickaxe.api.LoliRegistry;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import com.anotherstar.lolipickaxe.registry.ModBlocks;
import com.anotherstar.lolipickaxe.registry.ModEntities;
import com.anotherstar.lolipickaxe.registry.ModItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** Fabric 注册表实现：转发到旧工程已有的 Reg 持有者。 */
public final class FabricLoliRegistry implements LoliRegistry {

    public static final FabricLoliRegistry INSTANCE = new FabricLoliRegistry();

    private FabricLoliRegistry() {}

    @Override public Item smallLoliPickaxe() { return ModItems.SMALL_LOLI_PICKAXE.get(); }
    @Override public Item loliPickaxe() { return ModItems.LOLI_PICKAXE.get(); }
    @Override public Item entitySoulAddon() { return ModItems.ENTITY_SOUL_ADDON.get(); }
    @Override public Block storageLink() { return net.minecraft.world.level.block.Blocks.AIR; }
    @Override public EntityType<LoliEntity> loliEntity() { return ModEntities.LOLI.get(); }
}
