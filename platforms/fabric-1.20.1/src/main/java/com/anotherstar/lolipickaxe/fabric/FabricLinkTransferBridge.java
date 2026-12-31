package com.anotherstar.lolipickaxe.fabric;

import com.anotherstar.lolipickaxe.api.LinkTransferBridge;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import java.lang.reflect.Method;

/**
 * Fabric 链接方块传输实现。
 *
 * <p>物品 / 液体走 Fabric Transfer API 的 {@code ItemStorage.SIDED} 与
 * {@code FluidStorage.SIDED}；能量没有官方 Transfer API，通过反射探测可选的
 * TeamReborn Energy {@code EnergyStorage.SIDED}，未安装时该端口自然不搬运。</p>
 */
public final class FabricLinkTransferBridge implements LinkTransferBridge {

    public static final FabricLinkTransferBridge INSTANCE = new FabricLinkTransferBridge();

    private FabricLinkTransferBridge() {}

    @Override
    public ItemStack extractItems(BlockEntity neighbor, Direction side, int count) {
        if (neighbor == null || neighbor.getLevel() == null || count <= 0) return ItemStack.EMPTY;
        Storage<ItemVariant> storage = ItemStorage.SIDED.find(
                neighbor.getLevel(), neighbor.getBlockPos(), side);
        if (storage == null) return ItemStack.EMPTY;
        for (StorageView<ItemVariant> view : storage) {
            if (view.isResourceBlank() || view.getAmount() <= 0) continue;
            ItemVariant variant = view.getResource();
            long max = Math.min(count, view.getAmount());
            try (Transaction transaction = Transaction.openOuter()) {
                long moved = view.extract(variant, max, transaction);
                if (moved > 0) {
                    transaction.commit();
                    return variant.toStack((int) Math.min(moved, Integer.MAX_VALUE));
                }
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack insertItem(BlockEntity neighbor, Direction side, ItemStack stack) {
        if (neighbor == null || neighbor.getLevel() == null || stack.isEmpty()) return stack;
        Storage<ItemVariant> storage = ItemStorage.SIDED.find(
                neighbor.getLevel(), neighbor.getBlockPos(), side);
        if (storage == null) return stack;
        ItemVariant variant = ItemVariant.of(stack);
        try (Transaction transaction = Transaction.openOuter()) {
            long moved = storage.insert(variant, stack.getCount(), transaction);
            if (moved > 0) {
                transaction.commit();
                ItemStack rest = stack.copy();
                rest.shrink((int) Math.min(moved, rest.getCount()));
                return rest;
            }
        }
        return stack;
    }

    @Override
    public long extractFluid(BlockEntity neighbor, Direction side, String fluidId, int count) {
        if (neighbor == null || neighbor.getLevel() == null || count <= 0) return 0L;
        Fluid fluid = fluidById(fluidId);
        if (fluid == Fluids.EMPTY) return 0L;
        Storage<FluidVariant> storage = FluidStorage.SIDED.find(
                neighbor.getLevel(), neighbor.getBlockPos(), side);
        if (storage == null) return 0L;
        FluidVariant variant = FluidVariant.of(fluid);
        try (Transaction transaction = Transaction.openOuter()) {
            long moved = storage.extract(variant, count, transaction);
            if (moved > 0) {
                transaction.commit();
                return moved;
            }
        }
        return 0L;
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
        if (neighbor == null || neighbor.getLevel() == null || amount <= 0) return 0;
        Fluid fluid = fluidById(fluidId);
        if (fluid == Fluids.EMPTY) return 0;
        Storage<FluidVariant> storage = FluidStorage.SIDED.find(
                neighbor.getLevel(), neighbor.getBlockPos(), side);
        if (storage == null) return 0;
        FluidVariant variant = FluidVariant.of(fluid);
        try (Transaction transaction = Transaction.openOuter()) {
            long moved = storage.insert(variant, amount, transaction);
            if (moved > 0) {
                transaction.commit();
                return (int) Math.min(moved, Integer.MAX_VALUE);
            }
        }
        return 0;
    }

    @Override
    public boolean receiveEnergy(BlockEntity neighbor, Direction side, int amount) {
        if (neighbor == null || neighbor.getLevel() == null || amount <= 0) return false;
        try {
            Class<?> energyClass = Class.forName("teamreborn.energy.api.EnergyStorage");
            Object lookup = energyClass.getField("SIDED").get(null);
            if (lookup == null) return false;
            // 通过接口方法调用，避免实现类是包私有导致 IllegalAccessException。
            Object storage = net.fabricmc.fabric.api.lookup.v1.block.BlockApiLookup.class
                    .getMethod("find", net.minecraft.world.level.Level.class,
                            net.minecraft.core.BlockPos.class, Object.class)
                    .invoke(lookup, neighbor.getLevel(), neighbor.getBlockPos(), side);
            if (storage == null) return false;
            Method insert = findInsert(energyClass);
            if (insert == null) return false;
            try (Transaction transaction = Transaction.openOuter()) {
                Object result = insert.invoke(storage, (long) amount, transaction);
                if (result instanceof Long moved && moved > 0L) {
                    transaction.commit();
                    return true;
                }
            }
        } catch (Throwable ignored) {
            // 未安装 TeamReborn Energy：能量端口按“不支持”处理，其它端口不受影响。
        }
        return false;
    }

    private static Method findInsert(Class<?> energyClass) {
        for (Method method : energyClass.getMethods()) {
            if (!method.getName().equals("insert")) continue;
            Class<?>[] parameters = method.getParameterTypes();
            if (parameters.length != 2 || parameters[0] != long.class) continue;
            return method;
        }
        return null;
    }

    private static Fluid fluidById(String fluidId) {
        if (fluidId == null || fluidId.isEmpty()) return Fluids.EMPTY;
        ResourceLocation id = ResourceLocation.tryParse(fluidId);
        if (id == null) return Fluids.EMPTY;
        Fluid fluid = BuiltInRegistries.FLUID.get(id);
        return fluid == null ? Fluids.EMPTY : fluid;
    }
}
