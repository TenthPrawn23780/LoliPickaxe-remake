package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.anotherstar.lolipickaxe.api.Constants;


/** 客户端点击特殊格，由服务端统一结算，避免客户端预测与反作弊冲突。 */
public final class SpecialClickPacket implements CustomPacketPayload {

    /** 包 id：SpecialClickPacket（见 PACKET-IDS.md）。 */
    public static final CustomPacketPayload.Type<SpecialClickPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "special_click"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, SpecialClickPacket> STREAM_CODEC =
            StreamCodec.<RegistryFriendlyByteBuf, SpecialClickPacket>of((buf, pkt) -> pkt.encode(buf), SpecialClickPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static SpecialClickPacket decode(RegistryFriendlyByteBuf buf) { return new SpecialClickPacket(buf); }

    private int slot;
    private int button;

    public SpecialClickPacket() {}

    public SpecialClickPacket(int slot, int button) {
        this.slot = slot;
        this.button = button;
    }

    public SpecialClickPacket(FriendlyByteBuf buf) {
        this.slot = buf.readVarInt();
        this.button = buf.readVarInt();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(slot);
        buf.writeVarInt(button);
    }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 槽位/按键来自客户端，先做范围校验，越界直接忽略（不抛异常）。
            if (slot < 0 || slot >= LoliPickaxeMenu.STORAGE_SLOTS) return;
            if (button < 0 || button > 2) return;
            if (player.containerMenu instanceof LoliPickaxeMenu menu) {
                menu.handleSpecialClick(slot, button, player);
            }
        });
    }
}
