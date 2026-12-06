package com.anotherstar.lolipickaxe.compat;

import net.neoforged.neoforge.capabilities.ICapabilityProvider;

/**
 * 无限能量能力 stub。
 *
 * <p>NeoForge 1.21.1 的能量能力通过 {@code RegisterCapabilitiesEvent} 注册，
 * 简单返回空 provider 即可让能力查询安全失败（可选功能降级）。
 * 原 Forge 源工程引用了 InfiniteEnergy.provider() 但未提供实现，这里补齐 stub。</p>
 */
public final class InfiniteEnergy {

    private InfiniteEnergy() {}

    /** 返回空 provider：没有注册任何能力，查询方会安全地拿到 null。 */
    public static ICapabilityProvider provider() {
        return new ICapabilityProvider() {};
    }
}
