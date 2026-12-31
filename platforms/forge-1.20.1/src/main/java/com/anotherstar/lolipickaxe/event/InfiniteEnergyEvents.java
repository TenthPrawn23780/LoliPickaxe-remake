package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.core.Factorial;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;

/** 氪金萝莉：给持有者背包与饰品栏里的用电器无限充能。 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class InfiniteEnergyEvents {

    private InfiniteEnergyEvents() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Player player = event.player;
        if (player.level().isClientSide()) return;
        if (!com.anotherstar.lolipickaxe.config.LoliConfig.loliPickaxeInfiniteBattery) return;
        // 充满是幂等的，没必要每 tick 扫一遍背包；每 8 tick 一次足够。
        if ((player.tickCount & 7) != 0) return;
        if (!holdsLoliPickaxe(player)) return;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            charge(player.getInventory().getItem(i));
        }
        charge(player.getMainHandItem());
        charge(player.getOffhandItem());
        for (ItemStack stack : com.anotherstar.lolipickaxe.curios.CuriosCompat.stacks(player)) {
            charge(stack);
        }
    }

    /** 只有阶乘集合等级 ≥ 4 的萝莉才提供无限能量。 */
    private static boolean holdsLoliPickaxe(Player player) {
        if (isBatteryLoli(player.getMainHandItem())) return true;
        if (isBatteryLoli(player.getOffhandItem())) return true;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (isBatteryLoli(player.getInventory().getItem(i))) return true;
        }
        for (ItemStack stack : com.anotherstar.lolipickaxe.curios.CuriosCompat.stacks(player)) {
            if (isBatteryLoli(stack)) return true;
        }
        return false;
    }

    private static boolean isBatteryLoli(ItemStack stack) {
        return !stack.isEmpty()
                && stack.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem
                && Factorial.level(stack) >= 4;
    }

    private static void charge(ItemStack stack) {
        if (stack.isEmpty()) return;
        if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem) return;
        stack.getCapability(ForgeCapabilities.ENERGY).ifPresent(energy -> {
            if (!energy.canReceive()) return;
            // 瞬间充满：一次请求不够就继续补，直到充满或对方拒绝。
            for (int i = 0; i < 64; i++) {
                int needed = energy.getMaxEnergyStored() - energy.getEnergyStored();
                if (needed <= 0) break;
                int accepted = energy.receiveEnergy(needed, false);
                if (accepted <= 0) break;
            }
        });
    }
}
