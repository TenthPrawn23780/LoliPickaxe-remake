package com.anotherstar.lolipickaxe.compat;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.lang.reflect.Method;

/**
 * 通用机械热量（{@code HEAT_HANDLER}）传输。
 *
 * <p>与 {@link MekanismGas} 相同：Mekanism 没有 Fabric 版本，因此通过反射访问
 * {@code BlockEntity#getCapability} 与热量接口；运行时不存在时安全返回 {@code false}，
 * 不影响链接方块的物品/液体端口。</p>
 */
public final class MekanismHeat {

    private MekanismHeat() {}

    private static Object handler(BlockEntity entity, Direction side) {
        try {
            Class<?> caps = Class.forName("mekanism.common.capabilities.Capabilities");
            Object heatCap = caps.getField("HEAT_HANDLER").get(null);
            Class<?> capability = Class.forName("net.minecraftforge.common.capabilities.Capability");
            Method getCapability = BlockEntity.class.getMethod("getCapability", capability, Direction.class);
            Object lazy = getCapability.invoke(entity, heatCap, side);
            if (lazy == null) return null;
            Method orElse = lazy.getClass().getMethod("orElse", Object.class);
            return orElse.invoke(lazy, (Object) null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 从相邻方块吸收热量到萝莉 NBT。 */
    public static boolean pull(BlockEntity neighbor, Direction side, ItemStack loli, int amount) {
        Object handler = handler(neighbor, side);
        if (handler == null) return false;
        double moved = com.anotherstar.lolipickaxe.storage.LoliHeatStorage.insert(loli, amount);
        if (moved <= 0.0D) return false;
        if (!handleHeat(handler, -moved)) {
            // 对方拒绝吸收：把刚才记到萝莉身上的热量退回去，避免凭空生成。
            com.anotherstar.lolipickaxe.storage.LoliHeatStorage.extract(loli, moved);
            return false;
        }
        return true;
    }

    /** 把萝莉 NBT 的热量推入相邻方块。 */
    public static boolean push(BlockEntity neighbor, Direction side, ItemStack loli, int amount) {
        Object handler = handler(neighbor, side);
        if (handler == null) return false;
        double moved = com.anotherstar.lolipickaxe.storage.LoliHeatStorage.extract(loli, amount);
        if (moved <= 0.0D) return false;
        if (!handleHeat(handler, moved)) {
            com.anotherstar.lolipickaxe.storage.LoliHeatStorage.insert(loli, moved);
            return false;
        }
        return true;
    }

    private static boolean handleHeat(Object handler, double delta) {
        try {
            handler.getClass().getMethod("handleHeat", double.class).invoke(handler, delta);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
