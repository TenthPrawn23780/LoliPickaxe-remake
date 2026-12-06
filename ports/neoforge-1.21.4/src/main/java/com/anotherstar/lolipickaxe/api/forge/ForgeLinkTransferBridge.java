package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.api.LinkTransferBridge;
import com.anotherstar.lolipickaxe.storage.LoliFluidStorage;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * 链接方块传输实现：把所有 NeoForge Capabilities 访问集中在这里。
 *
 * <p>NeoForge 1.21 起 {@code level.getCapability(...)} 直接返回能力实例（可为 null），
 * 不再是 Forge 的 LazyOptional，因此这里统一用 null 判空。</p>
 */
public final class ForgeLinkTransferBridge implements LinkTransferBridge {

    public static final ForgeLinkTransferBridge INSTANCE = new ForgeLinkTransferBridge();

    private ForgeLinkTransferBridge() {}

    @Override
    public ItemStack extractItems(BlockEntity neighbor, Direction side, int count) {
        IItemHandler handler = neighbor.getLevel().getCapability(
                Capabilities.ItemHandler.BLOCK, neighbor.getBlockPos(),
                neighbor.getBlockState(), neighbor, side);
        if (handler == null) return ItemStack.EMPTY;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack simulated = handler.extractItem(slot, count, true);
            if (!simulated.isEmpty()) return handler.extractItem(slot, simulated.getCount(), false);
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack insertItem(BlockEntity neighbor, Direction side, ItemStack stack) {
        IItemHandler handler = neighbor.getLevel().getCapability(
                Capabilities.ItemHandler.BLOCK, neighbor.getBlockPos(),
                neighbor.getBlockState(), neighbor, side);
        if (handler == null) return stack;
        ItemStack remaining = stack;
        for (int slot = 0; slot < handler.getSlots() && !remaining.isEmpty(); slot++) {
            remaining = handler.insertItem(slot, remaining, false);
        }
        return remaining;
    }

    @Override
    public long extractFluid(BlockEntity neighbor, Direction side, String fluidId, int count) {
        IFluidHandler handler = neighbor.getLevel().getCapability(
                Capabilities.FluidHandler.BLOCK, neighbor.getBlockPos(),
                neighbor.getBlockState(), neighbor, side);
        if (handler == null) return 0L;
        Fluid fluid = LoliFluidStorage.byKey(fluidId);
        if (fluid == Fluids.EMPTY) return 0L;
        FluidStack drained = handler.drain(new FluidStack(fluid, count), IFluidHandler.FluidAction.EXECUTE);
        return drained == null || drained.isEmpty() ? 0L : drained.getAmount();
    }

    @Override
    public int insertFluid(BlockEntity neighbor, Direction side, String fluidId, int amount) {
        IFluidHandler handler = neighbor.getLevel().getCapability(
                Capabilities.FluidHandler.BLOCK, neighbor.getBlockPos(),
                neighbor.getBlockState(), neighbor, side);
        if (handler == null) return 0;
        Fluid fluid = LoliFluidStorage.byKey(fluidId);
        if (fluid == Fluids.EMPTY) return 0;
        return handler.fill(new FluidStack(fluid, amount), IFluidHandler.FluidAction.EXECUTE);
    }

    @Override
    public boolean receiveEnergy(BlockEntity neighbor, Direction side, int amount) {
        var handler = neighbor.getLevel().getCapability(
                Capabilities.EnergyStorage.BLOCK, neighbor.getBlockPos(),
                neighbor.getBlockState(), neighbor, side);
        if (handler == null) return false;
        handler.receiveEnergy(amount, false);
        return true;
    }
}
