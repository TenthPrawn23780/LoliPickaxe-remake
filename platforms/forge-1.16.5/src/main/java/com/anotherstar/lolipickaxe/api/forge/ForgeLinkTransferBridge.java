package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.api.LinkTransferBridge;
import com.anotherstar.lolipickaxe.storage.LoliFluidStorage;
import net.minecraft.fluid.Fluid;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.CapabilityEnergy;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;

/**
 * Forge 1.16.5 链接方块传输实现：把所有能力（capability）访问集中在这里。
 *
 * <p>1.16.5 没有 {@code ForgeCapabilities} 常量类，能力常量分别是
 * {@code CapabilityItemHandler.ITEM_HANDLER_CAPABILITY}、
 * {@code CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY}、{@code CapabilityEnergy.ENERGY}。</p>
 */
public final class ForgeLinkTransferBridge implements LinkTransferBridge {

    public static final ForgeLinkTransferBridge INSTANCE = new ForgeLinkTransferBridge();

    private ForgeLinkTransferBridge() {}

    @Override
    public ItemStack extractItems(TileEntity neighbor, Direction side, int count) {
        LazyOptional<IItemHandler> holder = neighbor.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, side);
        IItemHandler handler = holder.orElse(null);
        if (handler == null) return ItemStack.EMPTY;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack simulated = handler.extractItem(slot, count, true);
            if (!simulated.isEmpty()) {
                return handler.extractItem(slot, simulated.getCount(), false);
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack insertItem(TileEntity neighbor, Direction side, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return ItemStack.EMPTY;
        LazyOptional<IItemHandler> holder = neighbor.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, side);
        IItemHandler handler = holder.orElse(null);
        if (handler == null) return stack;
        ItemStack rest = stack.copy();
        for (int slot = 0; slot < handler.getSlots() && !rest.isEmpty(); slot++) {
            rest = handler.insertItem(slot, rest, false);
        }
        return rest;
    }

    @Override
    public long extractFluid(TileEntity neighbor, Direction side, String fluidId, int count) {
        LazyOptional<IFluidHandler> holder = neighbor.getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, side);
        IFluidHandler handler = holder.orElse(null);
        if (handler == null) return 0L;
        Fluid fluid = LoliFluidStorage.byKey(fluidId);
        if (fluid == net.minecraft.fluid.Fluids.EMPTY) return 0L;
        FluidStack simulated = handler.drain(new FluidStack(fluid, count), IFluidHandler.FluidAction.SIMULATE);
        if (simulated.isEmpty()) return 0L;
        FluidStack drained = handler.drain(simulated.copy(), IFluidHandler.FluidAction.EXECUTE);
        return drained == null ? 0L : drained.getAmount();
    }

    @Override
    public String[] extractAnyFluid(TileEntity neighbor, Direction side, int count) {
        LazyOptional<IFluidHandler> holder = neighbor.getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, side);
        IFluidHandler handler = holder.orElse(null);
        if (handler == null) return null;
        FluidStack simulated = handler.drain(count, IFluidHandler.FluidAction.SIMULATE);
        if (simulated.isEmpty()) return null;
        String id = net.minecraft.util.registry.Registry.FLUID
                .getKey(simulated.getFluid()).toString();
        FluidStack drained = handler.drain(simulated.copy(), IFluidHandler.FluidAction.EXECUTE);
        if (drained == null || drained.isEmpty()) return null;
        return new String[] {id, String.valueOf(drained.getAmount())};
    }

    @Override
    public int insertFluid(TileEntity neighbor, Direction side, String fluidId, int amount) {
        LazyOptional<IFluidHandler> holder = neighbor.getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, side);
        IFluidHandler handler = holder.orElse(null);
        if (handler == null) return 0;
        Fluid fluid = LoliFluidStorage.byKey(fluidId);
        if (fluid == null) return 0;
        return handler.fill(new FluidStack(fluid, amount), IFluidHandler.FluidAction.EXECUTE);
    }

    @Override
    public boolean receiveEnergy(TileEntity neighbor, Direction side, int amount) {
        LazyOptional<IEnergyStorage> holder = neighbor.getCapability(CapabilityEnergy.ENERGY, side);
        IEnergyStorage energy = holder.orElse(null);
        if (energy == null) return false;
        energy.receiveEnergy(amount, false);
        return true;
    }
}
