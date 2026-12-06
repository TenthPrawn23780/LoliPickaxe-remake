package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.anotherstar.lolipickaxe.api.Constants;
import net.minecraft.world.item.ItemStack;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;

public final class OpenUltimateStoragePacket implements CustomPacketPayload {

    /** 包 id：OpenUltimateStoragePacket（见 PACKET-IDS.md）。 */
    public static final CustomPacketPayload.Type<OpenUltimateStoragePacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "open_ultimate_storage"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenUltimateStoragePacket> STREAM_CODEC =
            StreamCodec.of(OpenUltimateStoragePacket::encode, OpenUltimateStoragePacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static OpenUltimateStoragePacket decode(RegistryFriendlyByteBuf buf) { return new OpenUltimateStoragePacket(buf); }
    public OpenUltimateStoragePacket() {}
    public OpenUltimateStoragePacket(FriendlyByteBuf buf) {}
    public void encode(FriendlyByteBuf buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 潜行：专属储物室；空手：优先饰品栏里的萝莉。
            if (player.isShiftKeyDown()) {
                PacketHelper.openUltimateStorage(player);
                return;
            }
            ItemStack curio = com.anotherstar.lolipickaxe.curios.CuriosCompat.firstLoli(player);
            if (!curio.isEmpty()) {
                PacketHelper.openLoliStorage(player, curio);
                return;
            }
            PacketHelper.openUltimateStorage(player);
        });
    }
}
