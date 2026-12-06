package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.anotherstar.lolipickaxe.api.Constants;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;

public final class UpdateLoliSettingsPacket implements CustomPacketPayload {

    /** 包 id：UpdateLoliSettingsPacket（见 PACKET-IDS.md）。 */
    public static final CustomPacketPayload.Type<UpdateLoliSettingsPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "update_loli_settings"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateLoliSettingsPacket> STREAM_CODEC =
            StreamCodec.of(UpdateLoliSettingsPacket::encode, UpdateLoliSettingsPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static UpdateLoliSettingsPacket decode(RegistryFriendlyByteBuf buf) { return new UpdateLoliSettingsPacket(buf); }
    public UpdateLoliSettingsPacket() {}
    public UpdateLoliSettingsPacket(FriendlyByteBuf buf) {}
    public void encode(FriendlyByteBuf buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (!(player.containerMenu instanceof LoliPickaxeMenu menu)) return;
            menu.savePage();
        });
    }
}
