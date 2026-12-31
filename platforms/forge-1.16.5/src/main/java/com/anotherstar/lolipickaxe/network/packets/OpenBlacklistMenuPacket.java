package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import net.minecraft.inventory.container.SimpleNamedContainerProvider;
import net.minecraft.util.text.ITextComponent;
import com.anotherstar.lolipickaxe.menu.LoliBlacklistMenu;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.util.text.TranslationTextComponent;

public final class OpenBlacklistMenuPacket {
    public OpenBlacklistMenuPacket() {}
    public OpenBlacklistMenuPacket(PacketBuffer buf) {}
    public void encode(PacketBuffer buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 黑名单：氪金萝莉与普通萝莉都可以打开，使用各自物品的 Blacklist NBT。
            if (!(ModNetwork.heldPickaxe(player).getItem()
                    instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
            player.openContainer(new SimpleNamedContainerProvider(
                    (id, inv, p) -> new LoliBlacklistMenu(id, inv), new TranslationTextComponent("container.lolipickaxe.blacklist")));
        });
    }
}
