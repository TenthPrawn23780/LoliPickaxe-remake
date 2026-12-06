package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.api.LoliRegistry;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.item.Item;
import net.minecraft.block.Block;

/**
 * 1.16.5 Forge 注册表实现（最小版）：尚未接入 DeferredRegister，所有取值返回 null。
 * LoliRegistryHolder 明确允许 null，核心战斗/存储逻辑不依赖这些对象。
 */
public final class ForgeRegistry implements LoliRegistry {

    public static final ForgeRegistry INSTANCE = new ForgeRegistry();

    private ForgeRegistry() {}

    @Override public Item smallLoliPickaxe() { return null; }
    @Override public Item loliPickaxe() { return null; }
    @Override public Item entitySoulAddon() { return null; }
    @Override public Block storageLink() { return null; }
    @Override public EntityType<LoliEntity> loliEntity() { return null; }
}
