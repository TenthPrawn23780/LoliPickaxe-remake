package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.api.Constants;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.core.Factorial;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 氪金萝莉：给持有者背包与饰品栏里的用电器无限充能。 */
@Mod.EventBusSubscriber(modid = Constants.MODID)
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
        // Forge 1.21.1 移除了 ItemStack#getCapability（物品能量改为 DataComponents），
        // 该可选功能在 1.21.1 下安全降级：不充电、不崩溃。
        // 若后续接入基于组件的能力实现，可在此处恢复充能逻辑。
    }
}
