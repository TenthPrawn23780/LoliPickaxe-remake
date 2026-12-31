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
            // 潜行不是必须的：潜行时优先开专属储物室。
            if (player.isShiftKeyDown()
                    && com.anotherstar.lolipickaxe.menu.UltimateStorageMenu.qualifies(player)) {
                PacketHelper.openUltimateStorage(player);
                return;
            }
            // 主手/副手持着萝莉就开它自己的储物室。
            ItemStack held = PacketHelper.handPickaxe(player);
            if (!held.isEmpty()) {
                PacketHelper.openLoliStorage(player, held);
                return;
            }
            // 空手：直接开专属储物室，不要求潜行。
            if (com.anotherstar.lolipickaxe.menu.UltimateStorageMenu.qualifies(player)) {
                PacketHelper.openUltimateStorage(player);
                return;
            }
            // 还没解锁专属储物室时，退回背包里那把萝莉的储物室。
            ItemStack carried = com.anotherstar.lolipickaxe.event.HeldLoliEvents.findPickaxe(player);
            if (!carried.isEmpty()) {
                PacketHelper.openLoliStorage(player, carried);
                return;
            }
            PacketHelper.openUltimateStorage(player);
        });
    }
}
