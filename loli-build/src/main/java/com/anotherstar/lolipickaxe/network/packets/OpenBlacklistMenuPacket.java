package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.network.chat.Component;
import net.minecraftforge.network.NetworkEvent;
import com.anotherstar.lolipickaxe.menu.LoliBlacklistMenu;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import java.util.function.Supplier;
import com.anotherstar.lolipickaxe.network.ModNetwork;

public final class OpenBlacklistMenuPacket {
    public OpenBlacklistMenuPacket() {}
    public OpenBlacklistMenuPacket(FriendlyByteBuf buf) {}
    public void encode(FriendlyByteBuf buf) {}
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            // 黑名单：氪金萝莉与普通萝莉都可以打开，使用各自物品的 Blacklist NBT。
            if (!(ModNetwork.heldPickaxe(player).getItem()
                    instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
            player.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> new LoliBlacklistMenu(id, inv), Component.translatable("container.lolipickaxe.blacklist")));
        });
    }
}
