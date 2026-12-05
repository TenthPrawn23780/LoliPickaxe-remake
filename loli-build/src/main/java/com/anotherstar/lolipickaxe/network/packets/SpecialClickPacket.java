package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** 客户端点击特殊格，由服务端统一结算，避免客户端预测与反作弊冲突。 */
public final class SpecialClickPacket {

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

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            if (player.containerMenu instanceof LoliPickaxeMenu menu) {
                menu.handleSpecialClick(slot, button, player);
            }
        });
    }
}
