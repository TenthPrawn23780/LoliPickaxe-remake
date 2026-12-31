package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;

public final class LeftAreaAttackPacket {
    public LeftAreaAttackPacket() {}
    public LeftAreaAttackPacket(FriendlyByteBuf buf) {}
    public void encode(FriendlyByteBuf buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = player.getMainHandItem();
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
