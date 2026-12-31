package com.anotherstar.lolipickaxe.compat;

/**
 * 无限能量兼容层（Fabric）。
 *
 * <p>Forge Energy 是 Forge 平台独有的能力系统，Fabric 没有对应概念，
 * 因此这里不实现任何能力接口，只保留与源本一致的类名与方法签名，
 * 供共享层按平台判断时引用。Fabric 侧「无限电池」的语义由物品 NBT 承载。</p>
 */
public final class InfiniteEnergy {

    private InfiniteEnergy() {}

    /** 与源本同名：Fabric 侧没有能力系统，返回 null 表示不注册能力。 */
    public static Object provider() {
        return null;
    }
}
