package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.CapabilityEnergy;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 氪金萝莉：给持有者背包与饰品栏里的用电器无限充能。
 *
 * <p>1.16.5 没有 ForgeCapabilities 常量，改用 CapabilityEnergy.ENERGY；
 * 能力读取返回 LazyOptional，未提供能量能力的物品直接跳过。</p>
 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID)
public final class InfiniteEnergyEvents {

    private InfiniteEnergyEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        PlayerEntity player = event.player;
        if (player == null || player.level.isClientSide) return;
        if (!EventSettings.getBoolean("loliPickaxeInfiniteBattery", true)) return;
        // 充满是幂等的，没必要每 tick 扫一遍背包；每 8 tick 一次足够。
        if ((player.tickCount & 7) != 0) return;
        if (!holdsLoliPickaxe(player)) return;
        for (int i = 0; i < player.inventory.getContainerSize(); i++) {
            charge(player.inventory.getItem(i));
        }
        charge(player.getMainHandItem());
        charge(player.getOffhandItem());
        for (ItemStack stack : CuriosCompat.stacks(player)) {
            charge(stack);
        }
    }

    /** 只有阶乘集合等级 ≥ 4 的萝莉才提供无限能量。 */
    private static boolean holdsLoliPickaxe(PlayerEntity player) {
        if (isBatteryLoli(player.getMainHandItem())) return true;
        if (isBatteryLoli(player.getOffhandItem())) return true;
        for (int i = 0; i < player.inventory.getContainerSize(); i++) {
            if (isBatteryLoli(player.inventory.getItem(i))) return true;
        }
        for (ItemStack stack : CuriosCompat.stacks(player)) {
            if (isBatteryLoli(stack)) return true;
        }
        return false;
    }

    private static boolean isBatteryLoli(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && stack.getItem() instanceof LoliPickaxeItem
                && Factorial.level(stack) >= 4;
    }

    private static void charge(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        if (stack.getItem() instanceof LoliPickaxeItem) return;
        LazyOptional<IEnergyStorage> optional = stack.getCapability(CapabilityEnergy.ENERGY);
        if (!optional.isPresent()) return;
        IEnergyStorage energy = optional.orElse(null);
        if (energy == null || !energy.canReceive()) return;
        // 瞬间充满：一次请求不够就继续补，直到充满或对方拒绝。
        for (int i = 0; i < 64; i++) {
            int needed = energy.getMaxEnergyStored() - energy.getEnergyStored();
            if (needed <= 0) break;
            int accepted = energy.receiveEnergy(needed, false);
            if (accepted <= 0) break;
        }
    }
}
