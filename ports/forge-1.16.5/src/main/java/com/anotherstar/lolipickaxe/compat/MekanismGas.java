package com.anotherstar.lolipickaxe.compat;

import com.anotherstar.lolipickaxe.storage.LoliGasStorage;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;

import java.lang.reflect.Method;
import java.math.BigInteger;

/**
 * 通用机械气体（IGasHandler / GAS_HANDLER）传输（1.16.5，反射实现）。
 *
 * <p>Mekanism 是**可选**模组：本工程不依赖它的 jar，因此全部走反射，
 * 未安装时 {@code Class.forName} 失败即按「不支持」返回，绝不抛
 * {@code NoClassDefFoundError}。储物室侧（{@code storage/LoliGasStorage}）
 * 只存「注册名 + 数量」的纯数据，只有这里才接触 Mekanism 类型。</p>
 *
 * <p>1.16.5 的 Mekanism 10.x API：能力常量 {@code Capabilities.GAS_HANDLER}，
 * 处理器 {@code IGasHandler}（{@code getTanks / getChemicalInTank / extractChemical /
 * insertChemical}），动作枚举 {@code mekanism.api.Action}，气体栈 {@code GasStack}。</p>
 */
public final class MekanismGas {

    private static final String CAPABILITIES = "mekanism.common.capabilities.Capabilities";
    private static final String GAS_HANDLER = "mekanism.api.chemical.gas.IGasHandler";
    private static final String GAS_STACK = "mekanism.api.chemical.gas.GasStack";
    private static final String ACTION = "mekanism.api.Action";
    private static final String MEKANISM_API = "mekanism.api.MekanismAPI";

    private MekanismGas() {}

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

    private static Object enumConstant(String className, String name) {
        Class<?> c = cls(className);
        if (c == null || !c.isEnum()) return null;
        for (Object constant : c.getEnumConstants()) {
            if (((Enum<?>) constant).name().equals(name)) return constant;
        }
        return null;
    }

    /** 取相邻方块的气体处理器；未安装 Mekanism 或方块不支持时返回 null。 */
    private static Object handler(TileEntity entity, Direction side) {
        if (entity == null) return null;
        Class<?> capabilities = cls(CAPABILITIES);
        if (capabilities == null) return null;
        try {
            Object constant = capabilities.getField("GAS_HANDLER").get(null);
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

    /** BigInteger 数量 -> long（饱和），避免溢出成负数。 */
    private static long clampAmount(BigInteger amount) {
        if (amount == null || amount.signum() <= 0) return 0L;
        return amount.min(BigInteger.valueOf(Long.MAX_VALUE)).longValue();
    }

    public static boolean pull(TileEntity neighbor, Direction side, ItemStack loli, int amount) {
        Object handler = handler(neighbor, side);
        if (handler == null) return false;
        Class<?> gasStackClass = cls(GAS_STACK);
        Object simulate = enumConstant(ACTION, "SIMULATE");
        Object execute = enumConstant(ACTION, "EXECUTE");
        if (gasStackClass == null || simulate == null || execute == null) return false;
        try {
            Method getTanks = method(handler.getClass(), "getTanks");
            Method getChemicalInTank = method(handler.getClass(), "getChemicalInTank", int.class);
            Method extract = method(handler.getClass(), "extractChemical", int.class, long.class,
                    cls(ACTION));
            Method isEmpty = method(gasStackClass, "isEmpty");
            Method getAmount = method(gasStackClass, "getAmount");
            Method getTypeRegistryName = method(gasStackClass, "getTypeRegistryName");
            if (getTanks == null || getChemicalInTank == null || extract == null) return false;
            int tanks = ((Number) getTanks.invoke(handler)).intValue();
            for (int tank = 0; tank < tanks; tank++) {
                Object stored = getChemicalInTank.invoke(handler, tank);
                if (stored == null || Boolean.TRUE.equals(isEmpty.invoke(stored))) continue;
                long storedAmount = ((Number) getAmount.invoke(stored)).longValue();
                Object simulated = extract.invoke(handler, tank, Math.min(storedAmount, (long) amount), simulate);
                if (simulated == null || Boolean.TRUE.equals(isEmpty.invoke(simulated))) continue;
                String gasId = String.valueOf(getTypeRegistryName.invoke(simulated));
                long simulatedAmount = ((Number) getAmount.invoke(simulated)).longValue();
                long accepted = LoliGasStorage.insert(loli, gasId, simulatedAmount);
                if (accepted <= 0L) continue;
                // 只按实际存入量抽取；如果实际抽到的更少，把差额退回储物室，避免凭空生成气体。
                Object drained = extract.invoke(handler, tank, accepted, execute);
                long actual = drained == null || Boolean.TRUE.equals(isEmpty.invoke(drained))
                        ? 0L : ((Number) getAmount.invoke(drained)).longValue();
                if (actual < accepted) {
                    LoliGasStorage.extract(loli, gasId, accepted - actual);
                }
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static boolean push(TileEntity neighbor, Direction side, ItemStack loli, int amount) {
        Object handler = handler(neighbor, side);
        if (handler == null) return false;
        Class<?> gasStackClass = cls(GAS_STACK);
        Object execute = enumConstant(ACTION, "EXECUTE");
        if (gasStackClass == null || execute == null) return false;
        try {
            Method insert = method(handler.getClass(), "insertChemical", gasStackClass, cls(ACTION));
            Method isEmpty = method(gasStackClass, "isEmpty");
            Method getAmount = method(gasStackClass, "getAmount");
            if (insert == null) return false;
            // 先确认注册名能解析成真实气体再取，避免「取出来了却放不回去」把气体直接丢掉。
            for (LoliGasStorage.Entry entry : LoliGasStorage.listEntries(loli)) {
                Object gas = resolveGas(entry.gasId());
                if (gas == null) continue;
                long want = Math.min(clampAmount(entry.amount()), Math.max(0, amount));
                if (want <= 0L) continue;
                long taken = LoliGasStorage.extract(loli, entry.gasId(), want);
                if (taken <= 0L) continue;
                Object stack = gasStackClass.getConstructor(gas.getClass(), long.class)
                        .newInstance(gas, taken);
                Object leftover = insert.invoke(handler, stack, execute);
                if (leftover != null && !Boolean.TRUE.equals(isEmpty.invoke(leftover))) {
                    LoliGasStorage.insert(loli, entry.gasId(), ((Number) getAmount.invoke(leftover)).longValue());
                }
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** 注册名 -> Gas；找不到或是空气体时返回 null。所有 Mekanism 注册表查询都集中在这里。 */
    private static Object resolveGas(String gasId) {
        if (gasId == null || gasId.isEmpty()) return null;
        Class<?> api = cls(MEKANISM_API);
        if (api == null) return null;
        try {
            Object registry = api.getMethod("gasRegistry").invoke(null);
            Method getValue = method(registry.getClass(), "getValue",
                    net.minecraft.util.ResourceLocation.class);
            if (getValue == null) return null;
            net.minecraft.util.ResourceLocation id = com.anotherstar.lolipickaxe.LoliPickaxe.tryResourceLocation(gasId);
            if (id == null) return null;
            Object gas = getValue.invoke(registry, id);
            if (gas == null) return null;
            Object emptyGas = api.getField("EMPTY_GAS").get(null);
            return gas == emptyGas ? null : gas;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
