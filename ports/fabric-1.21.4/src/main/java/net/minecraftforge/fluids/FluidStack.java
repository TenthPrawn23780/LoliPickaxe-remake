package net.minecraftforge.fluids;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * Forge FluidStack 的最小兼容层（仅 Fabric 移植工程内使用）。
 *
 * <p>只实现本模组实际用到的 API：fluid / amount / isEmpty / copy / setAmount。
 * 这样共享源码（LoliFluidStorage、链接方块等）无需改动即可在 Fabric 侧编译。</p>
 */
public final class FluidStack {

    public static final FluidStack EMPTY = new FluidStack(Fluids.EMPTY, 0);

    private Fluid fluid;
    private int amount;

    public FluidStack(Fluid fluid, int amount) {
        this.fluid = fluid == null ? Fluids.EMPTY : fluid;
        this.amount = this.fluid == Fluids.EMPTY ? 0 : Math.max(0, amount);
    }

    public Fluid getFluid() { return fluid; }
    public int getAmount() { return amount; }
    public void setAmount(int amount) { this.amount = fluid == Fluids.EMPTY ? 0 : Math.max(0, amount); }
    public boolean isEmpty() { return fluid == Fluids.EMPTY || amount <= 0; }

    public FluidStack copy() { return new FluidStack(fluid, amount); }

    /** 供 NBT 读写用的注册名。 */
    public String id() {
        return BuiltInRegistries.FLUID.getKey(fluid).toString();
    }

    public CompoundTag writeToNBT(CompoundTag tag) {
        tag.putString("FluidId", id());
        tag.putInt("Amount", amount);
        return tag;
    }
}
