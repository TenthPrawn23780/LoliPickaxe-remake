package com.anotherstar.lolipickaxe.fabric;

import com.anotherstar.lolipickaxe.api.LinkTransferBridge;
import com.anotherstar.lolipickaxe.storage.LoliFluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Fabric 链接方块传输实现：用 Fabric Transfer API（{@code ItemStorage.SIDED} /
 * {@code FluidStorage.SIDED}）访问相邻容器，语义与 Forge 版的 {@code IItemHandler} /
 * {@code IFluidHandler} 一一对应。
 *
 * <p>能量端口：Fabric API 没有标准能量接口（TeamReborn Energy 是独立模组），
 * 因此 {@link #receiveEnergy} 保持不支持；物品/液体端口完整工作。</p>
 */
public final class FabricLinkTransferBridge implements LinkTransferBridge {

    public static final FabricLinkTransferBridge INSTANCE = new FabricLinkTransferBridge();

    private FabricLinkTransferBridge() {}

    private static Storage<ItemVariant> items(BlockEntity neighbor, Direction side) {
        if (neighbor == null || neighbor.getLevel() == null) return null;
        return ItemStorage.SIDED.find(neighbor.getLevel(), neighbor.getBlockPos(), side);
    }

    private static Storage<FluidVariant> fluids(BlockEntity neighbor, Direction side) {
        if (neighbor == null || neighbor.getLevel() == null) return null;
        return FluidStorage.SIDED.find(neighbor.getLevel(), neighbor.getBlockPos(), side);
    }

    @Override
    public ItemStack extractItems(BlockEntity neighbor, Direction side, int count) {
        Storage<ItemVariant> storage = items(neighbor, side);
        if (storage == null || count <= 0) return ItemStack.EMPTY;
        try (Transaction tx = Transaction.openOuter()) {
            for (StorageView<ItemVariant> view : storage.nonEmptyViews()) {
                long want = Math.min(count, view.getAmount());
                if (want <= 0L) continue;
                long moved = view.extract(view.getResource(), want, tx);
                if (moved > 0L) {
                    tx.commit();
                    return view.getResource().toStack((int) Math.min(moved, Integer.MAX_VALUE));
                }
            }
            return ItemStack.EMPTY;
        }
    }

    @Override
    public ItemStack insertItem(BlockEntity neighbor, Direction side, ItemStack stack) {
        Storage<ItemVariant> storage = items(neighbor, side);
        if (storage == null || stack.isEmpty()) return stack;
        try (Transaction tx = Transaction.openOuter()) {
            long moved = storage.insert(ItemVariant.of(stack), stack.getCount(), tx);
            tx.commit();
            if (moved <= 0L) return stack;
            ItemStack rest = stack.copy();
            rest.shrink((int) Math.min(moved, rest.getCount()));
            return rest;
        }
    }

    @Override
    public long extractFluid(BlockEntity neighbor, Direction side, String fluidId, int count) {
        Storage<FluidVariant> storage = fluids(neighbor, side);
        if (storage == null || count <= 0) return 0L;
        try (Transaction tx = Transaction.openOuter()) {
            for (StorageView<FluidVariant> view : storage.nonEmptyViews()) {
                long want = Math.min(count, view.getAmount());
                if (want <= 0L) continue;
                long moved = view.extract(view.getResource(), want, tx);
                if (moved > 0L) {
                    tx.commit();
                    return moved;
                }
            }
            return 0L;
        }
    }

    @Override
    public String[] extractAnyFluid(BlockEntity neighbor, Direction side, int count) {
        if (neighbor == null || neighbor.getLevel() == null || count <= 0) return null;
        Storage<FluidVariant> storage = FluidStorage.SIDED.find(
                neighbor.getLevel(), neighbor.getBlockPos(), side);
        if (storage == null) return null;
        for (StorageView<FluidVariant> view : storage) {
            if (view.isResourceBlank() || view.getAmount() <= 0) continue;
            FluidVariant variant = view.getResource();
            long max = Math.min(count, view.getAmount());
            try (Transaction transaction = Transaction.openOuter()) {
                long moved = storage.extract(variant, max, transaction);
                if (moved > 0) {
                    transaction.commit();
                    String id = BuiltInRegistries.FLUID
                            .getKey(variant.getFluid()).toString();
                    return new String[] {id, String.valueOf(moved)};
                }
            }
        }
        return null;
    }

    @Override
    public int insertFluid(BlockEntity neighbor, Direction side, String fluidId, int amount) {
        Storage<FluidVariant> storage = fluids(neighbor, side);
        if (storage == null || amount <= 0) return 0;
        net.minecraft.world.level.material.Fluid fluid = LoliFluidStorage.byKey(fluidId);
        if (fluid == null || fluid == net.minecraft.world.level.material.Fluids.EMPTY) return 0;
        try (Transaction tx = Transaction.openOuter()) {
            long moved = storage.insert(FluidVariant.of(fluid), amount, tx);
            tx.commit();
            return (int) Math.min(moved, Integer.MAX_VALUE);
        }
    }

    @Override
    public boolean receiveEnergy(BlockEntity neighbor, Direction side, int amount) {
        // Fabric API 没有标准能量接口；能量端口在 Fabric 上不工作，其余端口不受影响。
        return false;
    }
}
