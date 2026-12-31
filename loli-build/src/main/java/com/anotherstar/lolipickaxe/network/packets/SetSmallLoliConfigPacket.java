package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import java.util.UUID;
import com.anotherstar.lolipickaxe.network.ModNetwork;

public final class SetSmallLoliConfigPacket {
    private String key = "";
    private String value = "";
    public SetSmallLoliConfigPacket() {}
    public SetSmallLoliConfigPacket(String key, String value) { this.key = key; this.value = value; }
    public SetSmallLoliConfigPacket(FriendlyByteBuf buf) { this.key = buf.readUtf(32); this.value = buf.readUtf(32); }
    public void encode(FriendlyByteBuf buf) { buf.writeUtf(key, 32); buf.writeUtf(value, 32); }
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            ItemStack stack = ModNetwork.heldPickaxe(player);
            if (stack.isEmpty()) return;
            // 氪金萝莉只允许修改自己的单件挖掘范围；其余单件配置仍只属于普通萝莉。
            if (stack.getItem() instanceof com.anotherstar.lolipickaxe.item.LoliPickaxeItem
                    && !"diggingRange".equals(key)) return;
            // 「非制作者使用」开关只有制作者能改。
            if ("creatorOnly".equals(key)) {
                java.util.UUID creator = com.anotherstar.lolipickaxe.core.Factorial.creator(stack);
                if (creator != null && !creator.equals(player.getUUID())) {
                    player.displayClientMessage(Component.translatable("message.lolipickaxe.not_creator_config"), true);
                    return;
                }
            }
            if (com.anotherstar.lolipickaxe.config.LegacyLoliSettings.set(stack, key, value)) {
                player.getInventory().setChanged();
            }
        });
    }
}
