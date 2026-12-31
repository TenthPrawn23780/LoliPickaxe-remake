package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import net.minecraft.network.FriendlyByteBuf;


/** 在储物室内移动特殊条目到另一个空格。 */
public final class MoveSpecialPacket implements CustomPacketPayload {

    /** 包 id：MoveSpecialPacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<MoveSpecialPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p10"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, MoveSpecialPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), MoveSpecialPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static MoveSpecialPacket decode(RegistryFriendlyByteBuf buf) { return new MoveSpecialPacket(buf); }


    private int kind;
    private String id = "";
    private int page;
    private int slot;

    public MoveSpecialPacket() {}

    public MoveSpecialPacket(int kind, String id, int page, int slot) {
        this.kind = kind;
        this.id = id;
        this.page = page;
        this.slot = slot;
    }

    public MoveSpecialPacket(FriendlyByteBuf buf) {
        this.kind = buf.readVarInt();
        this.id = buf.readUtf(256);
        this.page = buf.readVarInt();
        this.slot = buf.readVarInt();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(kind);
        buf.writeUtf(id, 256);
        buf.writeVarInt(page);
        buf.writeVarInt(slot);
    }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // kind / page / slot / id 全部来自客户端：先粗校验，menu 内部还会再按当前页校验一次。
            if (kind < com.anotherstar.lolipickaxe.storage.StorageSpecial.FLUID
                    || kind > com.anotherstar.lolipickaxe.storage.StorageSpecial.ENERGY) return;
            if (id == null || id.isEmpty() || id.length() > 256) return;
            if (slot < 0 || slot >= LoliPickaxeMenu.STORAGE_SLOTS) return;
            if (page < 0 || page > com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage.MAX_PAGE) return;
            if (player.containerMenu instanceof LoliPickaxeMenu menu) {
                menu.moveSpecial(kind, id, page, slot);
            }
        });
    }
}
