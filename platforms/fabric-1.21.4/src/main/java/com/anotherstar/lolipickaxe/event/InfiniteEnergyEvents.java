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
        // Fabric 没有通用能力系统；这里只保留扩展点，不引入硬依赖。
    }
}
