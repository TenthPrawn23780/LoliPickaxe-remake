package com.anotherstar.lolipickaxe.compat;

/**
 * 无限能量的 NeoForge 兼容占位。
 *
 * <p>NeoForge 1.21 重写了能力系统（Capabilities + RegisterCapabilitiesEvent），
 * 不再有 Forge 的 ICapabilityProvider。本模组的「无限电池」在中性实现下不注册能力，
 * 因此统一返回 null，查询方会安全地拿不到能量能力。</p>
 */
public final class InfiniteEnergy {

    private InfiniteEnergy() {}

    public static Object provider() { return null; }
}
