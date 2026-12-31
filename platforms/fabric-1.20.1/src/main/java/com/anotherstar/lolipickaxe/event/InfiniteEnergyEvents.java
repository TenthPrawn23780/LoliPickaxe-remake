package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.bridge.SubscribeEvent;
import com.anotherstar.lolipickaxe.bridge.TickEvent;
import com.anotherstar.lolipickaxe.config.LoliConfig;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 无限能量（主工程 event/InfiniteEnergyEvents 的 Fabric 对应实现）。
 *
 * <p>Fabric 没有 ForgeCapabilities.ENERGY，本实现保留持有判定与充能节奏，
 * 实际充能走可选 TeamReborn Energy 探测；缺失时这里自然 no-op。</p>
 */
public final class InfiniteEnergyEvents {

    private InfiniteEnergyEvents() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Player player = event.player;
        if (player.level().isClientSide()) return;
        if (!LoliConfig.loliPickaxeInfiniteBattery) return;
        if ((player.tickCount & 7) != 0) return;
        if (!holdsLoliPickaxe(player)) return;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            charge(player.getInventory().getItem(i));
        }
        charge(player.getMainHandItem());
        charge(player.getOffhandItem());
        for (ItemStack stack : CuriosCompat.stacks(player)) charge(stack);
    }

    private static boolean holdsLoliPickaxe(Player player) {
        if (isBatteryLoli(player.getMainHandItem())) return true;
        if (isBatteryLoli(player.getOffhandItem())) return true;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (isBatteryLoli(player.getInventory().getItem(i))) return true;
        }
        for (ItemStack stack : CuriosCompat.stacks(player)) {
            if (isBatteryLoli(stack)) return true;
        }
        return false;
    }

    private static boolean isBatteryLoli(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem && Factorial.level(stack) >= 4;
    }

    /** Fabric 侧的能量入口：通过反射探测 TeamReborn EnergyStorage，缺失时零影响。 */
    private static void charge(ItemStack stack) {
        if (stack.isEmpty()) return;
        if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) return;
        try {
            Class<?> energyClass = Class.forName("teamreborn.energy.api.EnergyStorage");
            Object lookup = energyClass.getField("ITEM").get(null);
            if (lookup == null) return;
            Object storage = findItemStorage(lookup, stack);
            if (storage == null) return;
            long capacity = ((Number) energyClass.getMethod("getCapacity").invoke(storage)).longValue();
            long amount = ((Number) energyClass.getMethod("getAmount").invoke(storage)).longValue();
            long needed = capacity - amount;
            if (needed <= 0L) return;
            java.lang.reflect.Method insert = findInsert(energyClass);
            if (insert == null) return;
            // 与 Forge 版一致：一次事务里请求充满，对方拒绝就停。
            try (net.fabricmc.fabric.api.transfer.v1.transaction.Transaction transaction =
                         net.fabricmc.fabric.api.transfer.v1.transaction.Transaction.openOuter()) {
                Object moved = insert.invoke(storage, needed, transaction);
                if (moved instanceof Number n && n.longValue() > 0L) {
                    transaction.commit();
                }
            }
        } catch (Throwable ignored) {
            // 未安装 TeamReborn Energy：Fabric 没有通用能量能力，跳过该物品。
        }
    }

    private static Object findItemStorage(Object lookup, ItemStack stack) {
        for (java.lang.reflect.Method method : lookup.getClass().getMethods()) {
            String name = method.getName();
            if (!name.equals("get") && !name.equals("find")) continue;
            if (method.getParameterCount() != 1 || method.getParameterTypes()[0] != ItemStack.class) continue;
            try {
                method.setAccessible(true);
                return method.invoke(lookup, stack);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static java.lang.reflect.Method findInsert(Class<?> energyClass) {
        for (java.lang.reflect.Method method : energyClass.getMethods()) {
            if (!method.getName().equals("insert")) continue;
            Class<?>[] parameters = method.getParameterTypes();
            if (parameters.length == 2 && parameters[0] == long.class) return method;
        }
        return null;
    }
}
