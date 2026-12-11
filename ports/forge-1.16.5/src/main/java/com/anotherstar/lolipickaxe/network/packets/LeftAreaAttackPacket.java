package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import com.anotherstar.lolipickaxe.core.Factorial;
import com.anotherstar.lolipickaxe.core.LoliPickaxeLevels;
import com.anotherstar.lolipickaxe.event.AreaAttackEvents;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.UpgradeType;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;

/** 客户端左键：请求服务端结算范围攻击。 */
public final class LeftAreaAttackPacket {

    public LeftAreaAttackPacket() {}

    public LeftAreaAttackPacket(PacketBuffer buf) {}

    public void encode(PacketBuffer buf) {}

    public void handle(PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = player.getMainHandItem();
            if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
            if (!Factorial.canUse(stack, player)) return;
            boolean ultimate = stack.getItem() instanceof LoliPickaxeItem;
            if (!ultimate
                    && LoliPickaxeLevels.get(stack, UpgradeType.QUARTZ) <= 0
                    && Factorial.level(stack) <= 0) return;
            AreaAttackEvents.leftAreaAttack(player, stack);
        });
    }
}
