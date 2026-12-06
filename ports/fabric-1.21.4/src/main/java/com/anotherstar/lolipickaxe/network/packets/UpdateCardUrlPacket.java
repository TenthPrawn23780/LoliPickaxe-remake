package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

public final class UpdateCardUrlPacket implements CustomPacketPayload {

    /** 包 id：UpdateCardUrlPacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<UpdateCardUrlPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p19"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateCardUrlPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), UpdateCardUrlPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static UpdateCardUrlPacket decode(RegistryFriendlyByteBuf buf) { return new UpdateCardUrlPacket(buf); }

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
