package com.anotherstar.lolipickaxe.api.neoforge;

import com.anotherstar.lolipickaxe.api.LinkTransferBridge;
import com.anotherstar.lolipickaxe.storage.LoliFluidStorage;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * 链接方块传输实现：把所有 NeoForge Capabilities 访问集中在这里。
 *
 * <p>NeoForge 1.21 起 {@code level.getCapability(...)} 直接返回能力实例（可为 null），
 * 不再是 Forge 的 LazyOptional，因此这里统一用 null 判空。</p>
 */
public final class NeoForgeLinkTransferBridge implements LinkTransferBridge {

    public static final NeoForgeLinkTransferBridge INSTANCE = new NeoForgeLinkTransferBridge();

    private NeoForgeLinkTransferBridge() {}

    private static IItemHandler items(BlockEntity neighbor, Direction side) {
        if (neighbor == null || neighbor.getLevel() == null) return null;
        return neighbor.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                neighbor.getBlockPos(), neighbor.getBlockState(), neighbor, side);
    }

    private static IFluidHandler fluids(BlockEntity neighbor, Direction side) {
        if (neighbor == null || neighbor.getLevel() == null) return null;
        return neighbor.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                neighbor.getBlockPos(), neighbor.getBlockState(), neighbor, side);
    }

    private static IEnergyStorage energy(BlockEntity neighbor, Direction side) {
        if (neighbor == null || neighbor.getLevel() == null) return null;
        return neighbor.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK,
                neighbor.getBlockPos(), neighbor.getBlockState(), neighbor, side);
    }

    @Override
    public ItemStack extractItems(BlockEntity neighbor, Direction side, int count) {
        IItemHandler handler = items(neighbor, side);
        if (handler == null) return ItemStack.EMPTY;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack simulated = handler.extractItem(slot, count, true);
            if (!simulated.isEmpty()) return handler.extractItem(slot, simulated.getCount(), false);
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack insertItem(BlockEntity neighbor, Direction side, ItemStack stack) {
        IItemHandler handler = items(neighbor, side);
        if (handler == null) return stack;
        ItemStack remaining = stack;
        for (int slot = 0; slot < handler.getSlots() && !remaining.isEmpty(); slot++) {
            remaining = handler.insertItem(slot, remaining, false);
        }
        return remaining;
    }

    @Override
    public long extractFluid(BlockEntity neighbor, Direction side, String fluidId, int count) {
        IFluidHandler handler = fluids(neighbor, side);
        if (handler == null) return 0L;
        Fluid fluid = LoliFluidStorage.byKey(fluidId);
        if (fluid == Fluids.EMPTY) return 0L;
        // 先模拟再执行，避免抽到一半发现装不下。
        FluidStack simulated = handler.drain(new FluidStack(fluid, count), IFluidHandler.FluidAction.SIMULATE);
        if (simulated.isEmpty()) return 0L;
        FluidStack drained = handler.drain(simulated, IFluidHandler.FluidAction.EXECUTE);
        return drained.isEmpty() ? 0L : drained.getAmount();
    }

    @Override
    public String[] extractAnyFluid(BlockEntity neighbor, Direction side, int count) {
        IFluidHandler handler = fluids(neighbor, side);
        if (handler == null) return null;
        FluidStack simulated = handler.drain(count, IFluidHandler.FluidAction.SIMULATE);
        if (simulated.isEmpty()) return null;
        String id = net.minecraft.core.registries.BuiltInRegistries.FLUID
                .getKey(simulated.getFluid()).toString();
        FluidStack drained = handler.drain(simulated.copy(), IFluidHandler.FluidAction.EXECUTE);
        if (drained == null || drained.isEmpty()) return null;
        return new String[] {id, String.valueOf(drained.getAmount())};
    }

    @Override
    public int insertFluid(BlockEntity neighbor, Direction side, String fluidId, int amount) {
        IFluidHandler handler = fluids(neighbor, side);
        if (handler == null) return 0;
        Fluid fluid = LoliFluidStorage.byKey(fluidId);
        if (fluid == Fluids.EMPTY) return 0;
        return handler.fill(new FluidStack(fluid, amount), IFluidHandler.FluidAction.EXECUTE);
    }

    @Override
    public boolean receiveEnergy(BlockEntity neighbor, Direction side, int amount) {
        IEnergyStorage storage = energy(neighbor, side);
        if (storage == null) return false;
        storage.receiveEnergy(amount, false);
        return true;
    }
}
