package com.anotherstar.lolipickaxe.compat;

import com.anotherstar.lolipickaxe.storage.LoliGasStorage;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.lang.reflect.Method;
import java.math.BigInteger;

/**
 * 通用机械气体（{@code IGasHandler} / {@code GAS_HANDLER}）传输。
 *
 * <p>Mekanism 只有 Forge/NeoForge 版本，Fabric 既没有 Forge 的 Capability 系统，也没有
 * Mekanism 可依赖。因此本类**全部通过反射**访问能力接口：运行时确实存在
 * {@code BlockEntity#getCapability} 与 Mekanism 的气体 API 时才搬运气体，否则安全返回
 * {@code false}（链接方块的气体端口保持不工作，其余端口不受影响）。</p>
 *
 * <p>储物室侧（{@code storage/LoliGasStorage}）只存「注册名 + 数量」的纯数据，
 * GasStack / 注册表查询都集中在这里转换，避免未安装通用机械时解析到 Mekanism 类抛
 * {@code NoClassDefFoundError}。</p>
 */
public final class MekanismGas {

    private MekanismGas() {}

    /** 反射拿到的能力对象；拿不到返回 null。 */
    private static Object handler(BlockEntity entity, Direction side) {
        try {
            Class<?> caps = Class.forName("mekanism.common.capabilities.Capabilities");
            Object gasCap = caps.getField("GAS_HANDLER").get(null);
            Class<?> capability = Class.forName("net.minecraftforge.common.capabilities.Capability");
            Method getCapability = BlockEntity.class.getMethod("getCapability", capability, Direction.class);
            Object lazy = getCapability.invoke(entity, gasCap, side);
            if (lazy == null) return null;
            Method orElse = lazy.getClass().getMethod("orElse", Object.class);
            return orElse.invoke(lazy, (Object) null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 注册名 -> Gas；找不到或是空气体时返回 null。 */
    private static Object byKey(String gasId) {
        if (gasId == null || gasId.isEmpty()) return null;
        try {
            net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.tryParse(gasId);
            if (id == null) return null;
            Class<?> api = Class.forName("mekanism.api.MekanismAPI");
            Object registry = api.getMethod("gasRegistry").invoke(null);
            Method getValue = registry.getClass().getMethod("getValue", net.minecraft.resources.ResourceLocation.class);
            Object gas = getValue.invoke(registry, id);
            Object empty = api.getField("EMPTY_GAS").get(null);
            return gas == null || gas == empty ? null : gas;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** BigInteger 数量 -> long（饱和），避免溢出成负数。 */
    private static long clampAmount(BigInteger amount) {
        if (amount == null || amount.signum() <= 0) return 0L;
        return amount.min(BigInteger.valueOf(Long.MAX_VALUE)).longValue();
    }

    public static boolean pull(BlockEntity neighbor, Direction side, ItemStack loli, int amount) {
        Object handler = handler(neighbor, side);
        if (handler == null) return false;
        try {
            Class<?> actionClass = Class.forName("mekanism.api.Action");
            Object simulate = actionClass.getField("SIMULATE").get(null);
            Object execute = actionClass.getField("EXECUTE").get(null);
            Method getTanks = handler.getClass().getMethod("getTanks");
            Method getInTank = handler.getClass().getMethod("getChemicalInTank", int.class);
            Method extract = handler.getClass().getMethod("extractChemical", int.class, long.class, actionClass);
            int tanks = (int) getTanks.invoke(handler);
            for (int tank = 0; tank < tanks; tank++) {
                Object stored = getInTank.invoke(handler, tank);
                if (isEmpty(stored)) continue;
                long storedAmount = amountOf(stored);
                Object simulated = extract.invoke(handler, tank, Math.min(storedAmount, amount), simulate);
                if (isEmpty(simulated)) continue;
                String gasId = typeName(simulated);
                long accepted = LoliGasStorage.insert(loli, gasId, amountOf(simulated));
                if (accepted <= 0L) continue;
                // 只按实际存入量抽取；如果实际抽到的更少，把差额退回储物室，避免凭空生成气体。
                Object drained = extract.invoke(handler, tank, accepted, execute);
                long actual = isEmpty(drained) ? 0L : amountOf(drained);
                if (actual < accepted) {
                    LoliGasStorage.extract(loli, gasId, accepted - actual);
                }
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static boolean push(BlockEntity neighbor, Direction side, ItemStack loli, int amount) {
        Object handler = handler(neighbor, side);
        if (handler == null) return false;
        try {
            Class<?> actionClass = Class.forName("mekanism.api.Action");
            Object execute = actionClass.getField("EXECUTE").get(null);
            Class<?> gasClass = Class.forName("mekanism.api.chemical.gas.Gas");
            Class<?> gasStackClass = Class.forName("mekanism.api.chemical.gas.GasStack");
            Method insert = handler.getClass().getMethod("insertChemical", gasStackClass, actionClass);
            java.lang.reflect.Constructor<?> stackCtor = gasStackClass.getConstructor(gasClass, long.class);
            // 先确认注册名能解析成真实气体再取，避免「取出来了却放不回去」把气体直接丢掉。
            for (LoliGasStorage.Entry entry : LoliGasStorage.listEntries(loli)) {
                Object gas = byKey(entry.gasId());
                if (gas == null) continue;
                long want = Math.min(clampAmount(entry.amount()), Math.max(0, amount));
                if (want <= 0L) continue;
                long taken = LoliGasStorage.extract(loli, entry.gasId(), want);
                if (taken <= 0L) continue;
                Object leftover = insert.invoke(handler, stackCtor.newInstance(gas, taken), execute);
                if (!isEmpty(leftover)) {
                    LoliGasStorage.insert(loli, entry.gasId(), amountOf(leftover));
                }
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static boolean isEmpty(Object stack) {
        try {
            return (boolean) stack.getClass().getMethod("isEmpty").invoke(stack);
        } catch (Throwable ignored) {
            return true;
        }
    }

    private static long amountOf(Object stack) {
        try {
            return ((Number) stack.getClass().getMethod("getAmount").invoke(stack)).longValue();
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    private static String typeName(Object stack) {
        try {
            return String.valueOf(stack.getClass().getMethod("getTypeRegistryName").invoke(stack));
        } catch (Throwable ignored) {
            return "";
        }
    }
}
