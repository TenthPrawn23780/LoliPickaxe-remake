package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import com.anotherstar.lolipickaxe.menu.UltimateStorageMenu;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;

public final class OpenPickaxeMenuPacket implements CustomPacketPayload {

    /** 包 id：OpenPickaxeMenuPacket（见 ports/PACKET-IDS.md）。 */
    public static final CustomPacketPayload.Type<OpenPickaxeMenuPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "open_pickaxe_menu"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，字节格式与其它平台完全一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenPickaxeMenuPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), OpenPickaxeMenuPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static OpenPickaxeMenuPacket decode(RegistryFriendlyByteBuf buf) { return new OpenPickaxeMenuPacket(buf); }
    public OpenPickaxeMenuPacket() {}
    public OpenPickaxeMenuPacket(FriendlyByteBuf buf) {}
    public void encode(FriendlyByteBuf buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 潜行：优先专属储物室。
            if (player.isShiftKeyDown()
                    && com.anotherstar.lolipickaxe.menu.UltimateStorageMenu.qualifies(player)) {
                PacketHelper.openUltimateStorage(player);
                return;
            }
            // 手上有就用手上的；空手则用饰品栏里的萝莉。
            ItemStack held = PacketHelper.handPickaxe(player);
            if (held.isEmpty()) held = com.anotherstar.lolipickaxe.curios.CuriosCompat.firstLoli(player);
            if (!held.isEmpty()) {
                PacketHelper.openLoliStorage(player, held);
                return;
            }
            // 没有萝莉时退回专属储物室。
            PacketHelper.openUltimateStorage(player);
        });
    }
}
