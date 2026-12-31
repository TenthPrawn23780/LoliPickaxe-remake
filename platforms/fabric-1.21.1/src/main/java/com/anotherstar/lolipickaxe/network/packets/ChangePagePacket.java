package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import com.anotherstar.lolipickaxe.api.Constants;

import net.minecraft.network.FriendlyByteBuf;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import com.anotherstar.lolipickaxe.storage.PagedPickaxeStorage;

public final class ChangePagePacket implements CustomPacketPayload {

    /** 包 id：ChangePagePacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<ChangePagePacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p2"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, ChangePagePacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), ChangePagePacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static ChangePagePacket decode(RegistryFriendlyByteBuf buf) { return new ChangePagePacket(buf); }


    /** 客户端一次只该发 ±1；伪造的大跨度按 ±MAX_DELTA 处理，避免瞬间跳到极远页。 */
    private static final int MAX_DELTA = 64;

    private int delta;

    public ChangePagePacket() { this(1); }

    public ChangePagePacket(int delta) { this.delta = delta; }

    public ChangePagePacket(FriendlyByteBuf buf) { this.delta = buf.readVarInt(); }

    public void encode(FriendlyByteBuf buf) { buf.writeVarInt(delta); }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (!(player.containerMenu instanceof LoliPickaxeMenu menu)) return;
            if (menu.pickaxe().isEmpty()) return;
            if (!ModNetwork.allowMenuAction(player, ModNetwork.ACTION_PAGE)) return;
            int step = Math.max(-MAX_DELTA, Math.min(MAX_DELTA, delta));
            if (step == 0) return;
            int page;
            if (PagedPickaxeStorage.isLoliPickaxe(menu.pickaxe())) {
                // 氪金萝莉：只向前无限开新页，后退到 0 为止，不做首尾循环。
                page = Math.max(0, menu.page() + step);
            } else {
                int pages = PagedPickaxeStorage.pageCount(menu.pickaxe());
                page = Math.floorMod(menu.page() + step, Math.max(1, pages));
            }
            // 页码统一由服务端钳制：氪金萝莉/阶乘集合的「无限页」也不会超过 MAX_PAGE。
            page = PagedPickaxeStorage.clampPage(page);
            if (page == menu.page()) return;
            menu.savePage();
            menu.setPage(page);
            PagedPickaxeStorage.setCurPage(menu.pickaxe(), page);
        });
    }
}
