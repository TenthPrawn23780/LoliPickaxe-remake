package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

public final class UpdateCardUrlPacket {
    private String url = "";
    public UpdateCardUrlPacket() {}
    public UpdateCardUrlPacket(String url) { this.url = url == null ? "" : url; }
    public UpdateCardUrlPacket(FriendlyByteBuf buf) { this.url = buf.readUtf(500); }
    public void encode(FriendlyByteBuf buf) { buf.writeUtf(url, 500); }
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = player.getMainHandItem();
            if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.OnlineCardItem)) return;
            if (url.isEmpty()) {
                if (com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack) != null) com.anotherstar.lolipickaxe.api.ItemDataHolder.get().tag(stack).remove("ImageUrl");
            } else {
                CompoundTag tag = com.anotherstar.lolipickaxe.api.ItemDataHolder.get().editableTag(stack);
                tag.putString("ImageUrl", url);
                com.anotherstar.lolipickaxe.api.ItemDataHolder.get().setTag(stack, tag);
            }
            player.getInventory().setChanged();
        });
    }
}
