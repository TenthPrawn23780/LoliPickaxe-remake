package com.anotherstar.lolipickaxe.compat;

/**
 * 萝莉物品的无限能量描述（Fabric 版）。
 *
 * <p>Fabric 没有 Forge 的 {@code ForgeCapabilities.ENERGY} / {@code ICapabilityProvider}，
 * 因此这里保留与 Forge 版完全一致的数值语义（可无限接收/抽取、存量恒为
 * {@link Integer#MAX_VALUE}），由 {@code InfiniteEnergyEvents} 通过可选的
 * TeamReborn Energy 反射接口给其它模组的用电器充能；未安装时该功能自然不生效。</p>
 */
public final class InfiniteEnergy {

    public static final InfiniteEnergy INSTANCE = new InfiniteEnergy();

    private InfiniteEnergy() {}

    public int receiveEnergy(int maxReceive, boolean simulate) {
        return Math.max(0, maxReceive);
    }

    public int extractEnergy(int maxExtract, boolean simulate) {
        return Math.max(0, maxExtract);
    }

    public int getEnergyStored() {
        return Integer.MAX_VALUE;
    }

    public int getMaxEnergyStored() {
        return Integer.MAX_VALUE;
    }

    public boolean canExtract() {
        return true;
    }

    public boolean canReceive() {
        return true;
    }

    /** 物品能力入口；Fabric 侧返回本单例，调用方按 Object 透传。 */
    public static Object provider() {
        return INSTANCE;
    }
}
