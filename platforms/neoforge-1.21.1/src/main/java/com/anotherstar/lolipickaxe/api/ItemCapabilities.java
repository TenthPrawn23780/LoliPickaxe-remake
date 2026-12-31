package com.anotherstar.lolipickaxe.api;

/**
 * 物品能力注入点。
 *
 * <p>Forge 用 {@code ICapabilityProvider initCapabilities(...)} 给萝莉镐挂无限能量；
 * Fabric 没有能力系统（能量功能按用户要求可降级），NeoForge 用 {@code IDataCapability}。
 * 把这段唯一与 loader 绑定的代码放在接口后面，物品本体就能进入共享源码层。</p>
 */
public interface ItemCapabilities {

    /** 返回的 provider 由平台自己 cast；共享层只透传，不关心具体类型。 */
    Object energyProvider(net.minecraft.world.item.ItemStack stack);
}
