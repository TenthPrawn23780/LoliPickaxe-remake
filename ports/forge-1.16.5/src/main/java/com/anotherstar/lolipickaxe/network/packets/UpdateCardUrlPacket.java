package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;

/** 设置在线卡片图片地址（写主手物品 NBT）。 */
public final class UpdateCardUrlPacket {

    private String url = "";

    public UpdateCardUrlPacket() {}

    public UpdateCardUrlPacket(String url) { this.url = url == null ? "" : url; }

    public UpdateCardUrlPacket(PacketBuffer buf) { this.url = buf.readUtf(500); }

    public void encode(PacketBuffer buf) { buf.writeUtf(url, 500); }

    public void handle(PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = player.getMainHandItem();
            if (!(stack.getItem() instanceof com.anotherstar.lolipickaxe.item.OnlineCardItem)) return;
            if (url.isEmpty()) {
                if (stack.getTag() != null) stack.getTag().remove("ImageUrl");
            } else {
                stack.getOrCreateTag().putString("ImageUrl", url);
            }
            player.inventory.setChanged();
        });
    }
}
