package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import com.anotherstar.lolipickaxe.menu.LoliPickaxeMenu;
import net.minecraft.network.PacketBuffer;

/** 客户端关闭/保存设置页时，让服务端把当前页数据回写 NBT。 */
public final class UpdateLoliSettingsPacket {

    public UpdateLoliSettingsPacket() {}

    public UpdateLoliSettingsPacket(PacketBuffer buf) {}

    public void encode(PacketBuffer buf) {}

    public void handle(PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            if (!(player.containerMenu instanceof LoliPickaxeMenu)) return;
            ((LoliPickaxeMenu) player.containerMenu).savePage();
        });
    }
}
