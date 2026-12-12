package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.network.chat.Component;
import com.anotherstar.lolipickaxe.menu.LoliBlacklistMenu;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;

public final class OpenBlacklistMenuPacket implements CustomPacketPayload {

    /** 包 id：OpenBlacklistMenuPacket（见 ports/PACKET-IDS.md）。 */
    public static final CustomPacketPayload.Type<OpenBlacklistMenuPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "open_blacklist_menu"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，字节格式与其它平台完全一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenBlacklistMenuPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), OpenBlacklistMenuPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static OpenBlacklistMenuPacket decode(RegistryFriendlyByteBuf buf) { return new OpenBlacklistMenuPacket(buf); }
    public OpenBlacklistMenuPacket() {}
    public OpenBlacklistMenuPacket(FriendlyByteBuf buf) {}
    public void encode(FriendlyByteBuf buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 黑名单：氪金萝莉与普通萝莉都可以打开，使用各自物品的 Blacklist NBT。
            if (!(ModNetwork.heldPickaxe(player).getItem()
                    instanceof com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem)) return;
            player.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> new LoliBlacklistMenu(id, inv), Component.translatable("container.lolipickaxe.blacklist")));
        });
    }
}
