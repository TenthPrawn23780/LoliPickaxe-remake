package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import java.util.function.Supplier;

public final class LeftAreaAttackPacket {
    public LeftAreaAttackPacket() {}
    public LeftAreaAttackPacket(FriendlyByteBuf buf) {}
    public void encode(FriendlyByteBuf buf) {}
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = player.getMainHandItem();
            // 氪金与普通萝莉都接受左键范围攻击；areaAttack 内部按类型分支。
            if (!(stack.getItem() instanceof SmallLoliPickaxeItem)) return;
            com.anotherstar.lolipickaxe.event.AreaAttackEvents.leftAreaAttack(player, stack);
        });
    }
}
