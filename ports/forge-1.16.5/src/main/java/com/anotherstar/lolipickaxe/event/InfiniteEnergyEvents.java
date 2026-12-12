package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.core.Factorial;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraftforge.energy.CapabilityEnergy;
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
        PlayerEntity player = event.player;
        if (player.world.isRemote) return;
        if (!com.anotherstar.lolipickaxe.config.LoliConfig.loliPickaxeInfiniteBattery) return;
        // 充满是幂等的，没必要每 tick 扫一遍背包；每 8 tick 一次足够。
        if ((player.ticksExisted & 7) != 0) return;
        if (!holdsLoliPickaxe(player)) return;
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            charge(player.inventory.getStackInSlot(i));
        }
        charge(player.getHeldItemMainhand());
        charge(player.getHeldItemOffhand());
        for (ItemStack stack : com.anotherstar.lolipickaxe.curios.CuriosCompat.stacks(player)) {
            charge(stack);
        }
    }

    /** 只有阶乘集合等级 ≥ 4 的萝莉才提供无限能量。 */
    private static boolean holdsLoliPickaxe(PlayerEntity player) {
        if (isBatteryLoli(player.getHeldItemMainhand())) return true;
        if (isBatteryLoli(player.getHeldItemOffhand())) return true;
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            if (isBatteryLoli(player.inventory.getStackInSlot(i))) return true;
        }
        for (ItemStack stack : com.anotherstar.lolipickaxe.curios.CuriosCompat.stacks(player)) {
            if (isBatteryLoli(stack)) return true;
        }
        return false;
    }

    private static boolean isBatteryLoli(ItemStack stack) {
        return !stack.isEmpty()
                && stack.getItem() instanceof LoliPickaxeItem
                && Factorial.level(stack) >= 4;
    }

    private static void charge(ItemStack stack) {
        if (stack.isEmpty()) return;
        if (stack.getItem() instanceof LoliPickaxeItem) return;
        stack.getCapability(net.minecraftforge.energy.CapabilityEnergy.ENERGY).ifPresent(energy -> {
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
