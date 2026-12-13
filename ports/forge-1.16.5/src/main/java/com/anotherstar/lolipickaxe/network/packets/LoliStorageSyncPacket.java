package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import com.anotherstar.lolipickaxe.storage.LoliStore;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.PacketBuffer;

/**
 * 服务端 → 客户端：把某一页的完整内容推给客户端。
 *
 * <p>储物室不走 {@code ContainerScreen}，所以内容全部靠这个包同步；
 * 客户端收到后直接打开/刷新界面。</p>
 */
public final class LoliStorageSyncPacket {

    private int page;
    private int pageCount;
    private CompoundNBT data;

    public LoliStorageSyncPacket() {}

    public LoliStorageSyncPacket(int page, int pageCount, LoliStore.Page content) {
        this.page = page;
        this.pageCount = pageCount;
        this.data = LoliStore.toTag(content);
    }

    public LoliStorageSyncPacket(PacketBuffer buf) {
        this.page = buf.readVarInt();
        this.pageCount = buf.readVarInt();
        CompoundNBT tag = buf.readCompoundTag();
        this.data = tag == null ? new CompoundNBT() : tag;
    }

    public void encode(PacketBuffer buf) {
        buf.writeVarInt(page);
        buf.writeVarInt(pageCount);
        buf.writeCompoundTag(data == null ? new CompoundNBT() : data);
    }

    public void handle(PacketContext ctx) {
        try {
            if (!ctx.serverSide()) {
                final int p = page;
                final int total = pageCount;
                final CompoundNBT tag = data;
                ctx.enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                        net.minecraftforge.api.distmarker.Dist.CLIENT,
                        () -> () -> com.anotherstar.lolipickaxe.client.LoliStorageClient
                                .accept(p, total, tag)));
            }
        } finally {
            ctx.setHandled();
        }
    }
}
