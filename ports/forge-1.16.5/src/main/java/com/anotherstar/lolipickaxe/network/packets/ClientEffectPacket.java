package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import net.minecraft.network.PacketBuffer;

/** 服务端 → 客户端：「崩溃 / 蓝屏 / 无响应」界面特效。 */
public final class ClientEffectPacket {

    private int type;
    private int ticks;

    public ClientEffectPacket() {}

    public ClientEffectPacket(int type, int ticks) {
        this.type = type;
        this.ticks = ticks;
    }

    public ClientEffectPacket(PacketBuffer buf) {
        this.type = buf.readVarInt();
        this.ticks = buf.readVarInt();
    }

    public void encode(PacketBuffer buf) {
        buf.writeVarInt(type);
        buf.writeVarInt(ticks);
    }

    public void handle(PacketContext ctx) {
        try {
            if (!ctx.serverSide()) {
                ctx.enqueueWork(new Runnable() {
                    @Override
                    public void run() {
                        PacketHelper.client(handlers -> handlers.showEffect(type, ticks));
                    }
                });
            }
        } finally {
            ctx.setHandled();
        }
    }
}
