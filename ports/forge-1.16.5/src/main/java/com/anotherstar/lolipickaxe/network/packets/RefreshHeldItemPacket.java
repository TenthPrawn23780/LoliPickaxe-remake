package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import net.minecraft.network.PacketBuffer;

/**
 * 服务端 → 客户端：请求客户端刷新手持物品显示。
 *
 * <p>1.16.5 没有「重发手持物 NBT」的独立包，客户端只需要把背包标记为已变更，
 * 渲染/提示就会重新读取最新的 ItemStack 数据。</p>
 */
public final class RefreshHeldItemPacket {

    public RefreshHeldItemPacket() {}

    public RefreshHeldItemPacket(PacketBuffer buf) {}

    public void encode(PacketBuffer buf) {}

    public void handle(PacketContext ctx) {
        try {
            if (!ctx.serverSide()) {
                ctx.enqueueWork(new Runnable() {
                    @Override
                    public void run() {
                        PacketHelper.clientRun(new Runnable() {
                            @Override
                            public void run() {
                                net.minecraft.client.Minecraft minecraft =
                                        net.minecraft.client.Minecraft.getInstance();
                                if (minecraft.player != null && minecraft.player.inventory != null) {
                                    minecraft.player.inventory.setChanged();
                                }
                            }
                        });
                    }
                });
            }
        } finally {
            ctx.setHandled();
        }
    }
}
