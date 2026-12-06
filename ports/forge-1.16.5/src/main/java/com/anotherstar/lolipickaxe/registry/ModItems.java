package com.anotherstar.lolipickaxe.registry;

import com.anotherstar.lolipickaxe.entity.LoliEntity;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityType;
import net.minecraft.item.Item;
import net.minecraftforge.registries.RegistryObject;

/**
 * Forge 注册表的 1.16.5 最小 stub。
 *
 * <p>只保留 ForgeRegistry 转发所需的 RegistryObject 字段与签名。当前没有真正的注册
 * 流程，所有 get() 返回 null；持有者会容忍 null，核心战斗/存储逻辑不直接依赖这些对象。
 * 接入真实注册时把字段换成 DeferredRegister.register() 的返回值即可。</p>
 */
public final class ModItems {

    private ModItems() {}

    public static final RegistryObject<Item> SMALL_LOLI_PICKAXE = constant(null);
    public static final RegistryObject<Item> LOLI_PICKAXE = constant(null);
    public static final RegistryObject<Item> ENTITY_SOUL_ADDON = constant(null);

    /** 便于后续接入的 typed 常量（保留具体物品类的类型信息）。 */
    public static final RegistryObject<SmallLoliPickaxeItem> SMALL_LOLI_PICKAXE_TYPED = constant(null);
    public static final RegistryObject<LoliPickaxeItem> LOLI_PICKAXE_TYPED = constant(null);

    private static <T> RegistryObject<T> constant(T value) {
        return new RegistryObject<T>("", () -> value) {};
    }
}
