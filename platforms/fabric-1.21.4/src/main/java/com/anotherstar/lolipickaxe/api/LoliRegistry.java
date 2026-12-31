package com.anotherstar.lolipickaxe.api;

import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * 注册表访问抽象。
 *
 * <p>共享源码（mixin / combat / core / storage / entity）需要拿到本模组的物品、
 * 方块与实体类型。Forge 用 {@code RegistryObject.get()}，Fabric 用
 * {@code Registry.register} 返回的对象，NeoForge 与 Forge 类似。
 * 把这些访问收敛到一个接口，共享源码就完全不依赖任何 loader 的注册表 API。</p>
 *
 * <p>各平台在注册阶段结束后调用 {@link LoliRegistryHolder#install(LoliRegistry)}，
 * 之后共享源码随时可以安全取值。</p>
 */
public interface LoliRegistry {

    Item smallLoliPickaxe();

    Item loliPickaxe();

    Item entitySoulAddon();

    /** Fabric 版暂不提供储物室链接方块，返回空气。 */
    default Block storageLink() { return net.minecraft.world.level.block.Blocks.AIR; }

    EntityType<LoliEntity> loliEntity();
}
