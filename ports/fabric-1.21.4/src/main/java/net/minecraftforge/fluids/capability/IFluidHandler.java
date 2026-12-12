package net.minecraftforge.fluids.capability;

import net.minecraftforge.fluids.FluidStack;

/**
 * Forge IFluidHandler 的最小兼容层（仅 Fabric 移植工程内使用）。
 *
 * <p>只声明本模组实际用到的 7 个方法，让共享源码（FluidSlotHandler 等）
 * 无需改动即可在 Fabric 侧编译。Fabric 侧不注册任何真实流体能力。</p>
 */
public interface IFluidHandler {

    /** 执行语义：立即生效 / 仅模拟。 */
    enum FluidAction {
        EXECUTE,
        SIMULATE;

        /** 与 Forge 一致：EXECUTE 时才真正写数据。 */
        public boolean execute() { return this == EXECUTE; }
        public boolean simulate() { return this == SIMULATE; }
    }

    int getTanks();

    FluidStack getFluidInTank(int tank);

    int getTankCapacity(int tank);

    boolean isFluidValid(int tank, FluidStack stack);

    int fill(FluidStack resource, FluidAction action);

    FluidStack drain(FluidStack resource, FluidAction action);

    FluidStack drain(int maxDrain, FluidAction action);
}
