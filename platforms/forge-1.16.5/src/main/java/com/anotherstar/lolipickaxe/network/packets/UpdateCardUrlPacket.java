package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import net.minecraft.item.ItemStack;

public final class UpdateCardUrlPacket {
    private String url = "";
    public UpdateCardUrlPacket() {}
    public UpdateCardUrlPacket(String url) { this.url = url == null ? "" : url; }
    public UpdateCardUrlPacket(PacketBuffer buf) { this.url = buf.readString(500); }
    public void encode(PacketBuffer buf) { buf.writeString(url, 500); }
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = player.getHeldItemMainhand();
            if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.OnlineCardItem)) return;
            if (url.isEmpty()) {
                if (stack.getTag() != null) stack.getTag().remove("ImageUrl");
            } else {
                stack.getOrCreateTag().putString("ImageUrl", url);
            }
            player.inventory.markDirty();
        });
    }
}
