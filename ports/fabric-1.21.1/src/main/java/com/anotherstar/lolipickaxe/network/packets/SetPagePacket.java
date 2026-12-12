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

public final class SetPagePacket implements CustomPacketPayload {

    /** 包 id：SetPagePacket（见 PACKET-IDS.md，路径与协议 id 一一对应）。 */
    public static final CustomPacketPayload.Type<SetPagePacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MODID, "p3"));

    /** 复用原 FriendlyByteBuf 编解码逻辑，保持与 Forge 版字节级一致。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, SetPagePacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> pkt.encode(buf), SetPagePacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static SetPagePacket decode(RegistryFriendlyByteBuf buf) { return new SetPagePacket(buf); }

    private int page;

    public SetPagePacket() { this(0); }

    public SetPagePacket(int page) { this.page = page; }

    public SetPagePacket(FriendlyByteBuf buf) { this.page = buf.readVarInt(); }

    public void encode(FriendlyByteBuf buf) { buf.writeVarInt(Math.max(0, page)); }

    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (!(player.containerMenu instanceof LoliPickaxeMenu menu)) return;
            if (menu.pickaxe().isEmpty()) return;
            if (!ModNetwork.allowMenuAction(player, ModNetwork.ACTION_PAGE)) return;
            // 客户端传来的页码一律不可信：先按硬上限钳制，再按升级等级决定的页数上限钳制。
            int target = PagedPickaxeStorage.clampPage(page);
            if (!PagedPickaxeStorage.isLoliPickaxe(menu.pickaxe())) {
                target = Math.min(target, menu.maxPage());
            }
            if (target < 0 || target > PagedPickaxeStorage.MAX_PAGE) return;
            if (target == menu.page()) return;
            menu.savePage();
            menu.setPage(target);
            PagedPickaxeStorage.setCurPage(menu.pickaxe(), target);
        });
    }
}
