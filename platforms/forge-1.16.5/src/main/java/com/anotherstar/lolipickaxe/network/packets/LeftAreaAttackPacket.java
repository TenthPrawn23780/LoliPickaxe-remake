package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import net.minecraft.item.ItemStack;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;

public final class LeftAreaAttackPacket {
    public LeftAreaAttackPacket() {}
    public LeftAreaAttackPacket(PacketBuffer buf) {}
    public void encode(PacketBuffer buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = player.getHeldItemMainhand();
            if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
            if (!com.anotherstar.lolipickaxe.core.Factorial.canUse(stack, player)) return;
            boolean ultimate = stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
            if (!ultimate && com.anotherstar.lolipickaxe.core.LoliPickaxeLevels.get(
                    stack, com.anotherstar.lolipickaxe.item.UpgradeType.QUARTZ) <= 0
                    && com.anotherstar.lolipickaxe.core.Factorial.level(stack) <= 0) return;
            com.anotherstar.lolipickaxe.event.AreaAttackEvents.leftAreaAttack(player, stack);
        });
    }
}
