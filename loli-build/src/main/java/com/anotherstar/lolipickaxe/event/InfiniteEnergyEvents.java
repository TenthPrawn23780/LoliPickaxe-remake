package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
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
        if ((player.tickCount & 3) != 0) return;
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

    private static boolean holdsLoliPickaxe(Player player) {
        if (player.getMainHandItem().getItem() instanceof LoliPickaxeItem) return true;
        if (player.getOffhandItem().getItem() instanceof LoliPickaxeItem) return true;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).getItem() instanceof LoliPickaxeItem) return true;
        }
        for (ItemStack stack : com.anotherstar.lolipickaxe.curios.CuriosCompat.stacks(player)) {
            if (stack.getItem() instanceof LoliPickaxeItem) return true;
        }
        return false;
    }

    private static void charge(ItemStack stack) {
        if (stack.isEmpty()) return;
        if (stack.getItem() instanceof LoliPickaxeItem) return;
        stack.getCapability(ForgeCapabilities.ENERGY).ifPresent(energy -> {
            int needed = energy.getMaxEnergyStored() - energy.getEnergyStored();
            if (needed > 0 && energy.canReceive()) energy.receiveEnergy(needed, false);
        });
    }
}
