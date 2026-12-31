package com.anotherstar.lolipickaxe.compat;

/**
 * 无限能量兼容层（Fabric）。
 *
 * <p>Forge Energy（{@code IEnergyStorage} / {@code ForgeCapabilities.ENERGY}）是 Forge 独有的
 * 能力系统，Fabric 没有对应概念，也没有 {@code ICapabilityProvider}。因此这里不实现任何 Forge
 * 接口，只保留与源本一致的类名与 {@link #provider()} 入口：返回 {@code null} 表示「本平台不注册
 * 能量能力」，调用方（{@code api/fabric/FabricItemCapabilities}）据此降级，不影响其它功能。</p>
 *
 * <p>配置项 {@code loliPickaxeInfiniteBattery} 仍然照常读写；等未来接入 TeamReborn Energy 之类的
 * Fabric 能量 API 时，只需在此处返回对应的 provider 即可，业务代码无需改动。</p>
 */
public final class InfiniteEnergy {

    private InfiniteEnergy() {}

    /** 与源本同名：Fabric 侧没有能力系统，返回 null 表示不注册能力。 */
    public static Object provider() { return null; }
}
