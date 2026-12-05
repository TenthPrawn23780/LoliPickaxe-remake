package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;

public final class UpdateCardUrlPacket {
    private String url = "";
    public UpdateCardUrlPacket() {}
    public UpdateCardUrlPacket(String url) { this.url = url == null ? "" : url; }
    public UpdateCardUrlPacket(FriendlyByteBuf buf) { this.url = buf.readUtf(500); }
    public void encode(FriendlyByteBuf buf) { buf.writeUtf(url, 500); }
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = player.getMainHandItem();
            if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.OnlineCardItem)) return;
            if (url.isEmpty()) {
                if (stack.getTag() != null) stack.getTag().remove("ImageUrl");
            } else {
                stack.getOrCreateTag().putString("ImageUrl", url);
            }
            player.getInventory().setChanged();
        });
    }
}
