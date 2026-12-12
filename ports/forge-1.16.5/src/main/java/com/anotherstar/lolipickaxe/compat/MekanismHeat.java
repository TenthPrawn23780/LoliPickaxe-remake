package com.anotherstar.lolipickaxe.compat;

import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;

import java.lang.reflect.Method;

/**
 * 通用机械热量（HEAT_HANDLER）传输（1.16.5，反射实现）。
 *
 * <p>与 {@link MekanismGas} 一样：Mekanism 是可选模组，本工程不依赖它的 jar，
 * 未安装时能力查询失败即按「不支持」返回，不会崩溃。
 * 1.16.5 Mekanism 10.x 的热处理器是 {@code mekanism.api.heat.IHeatHandler}，
 * 传热入口 {@code handleHeat(double)}，能力常量 {@code Capabilities.HEAT_HANDLER}。</p>
 */
public final class MekanismHeat {

    private static final String CAPABILITIES = "mekanism.common.capabilities.Capabilities";

    private MekanismHeat() {}

    private static Class<?> cls(String name) {
        try {
            return Class.forName(name);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Method method(Class<?> owner, String name, Class<?>... args) {
        if (owner == null) return null;
        try {
            Method m = owner.getMethod(name, args);
            m.setAccessible(true);
            return m;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object handler(TileEntity entity, Direction side) {
        if (entity == null) return null;
        Class<?> capabilities = cls(CAPABILITIES);
        if (capabilities == null) return null;
        try {
            Object constant = capabilities.getField("HEAT_HANDLER").get(null);
            Method getCapability = method(entity.getClass(), "getCapability",
                    Class.forName("net.minecraftforge.common.capabilities.Capability"), Direction.class);
            if (getCapability == null) return null;
            Object lazy = getCapability.invoke(entity, constant, side);
            if (lazy == null) return null;
            Method orElse = method(lazy.getClass(), "orElse", Object.class);
            return orElse == null ? null : orElse.invoke(lazy, (Object) null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 从相邻方块吸收热量到萝莉 NBT。 */
    public static boolean pull(TileEntity neighbor, Direction side, ItemStack loli, int amount) {
        Object handler = handler(neighbor, side);
        if (handler == null) return false;
        Method handleHeat = method(handler.getClass(), "handleHeat", double.class);
        if (handleHeat == null) return false;
        double moved = com.anotherstar.lolipickaxe.storage.LoliHeatStorage.insert(loli, amount);
        if (moved <= 0.0D) return false;
        try {
            handleHeat.invoke(handler, -moved);
        } catch (Throwable ignored) {
            return false;
        }
        return true;
    }

    /** 把萝莉 NBT 的热量推入相邻方块。 */
    public static boolean push(TileEntity neighbor, Direction side, ItemStack loli, int amount) {
        Object handler = handler(neighbor, side);
        if (handler == null) return false;
        Method handleHeat = method(handler.getClass(), "handleHeat", double.class);
        if (handleHeat == null) return false;
        double moved = com.anotherstar.lolipickaxe.storage.LoliHeatStorage.extract(loli, amount);
        if (moved <= 0.0D) return false;
        try {
            handleHeat.invoke(handler, moved);
        } catch (Throwable ignored) {
            return false;
        }
        return true;
    }
}
